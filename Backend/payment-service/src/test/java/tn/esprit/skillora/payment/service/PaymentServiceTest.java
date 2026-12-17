package tn.esprit.skillora.payment.service;

import feign.FeignException;
import feign.Request;
import feign.RequestTemplate;
import tn.esprit.skillora.payment.client.ClasseClient;
import tn.esprit.skillora.payment.client.CourseClient;
import tn.esprit.skillora.payment.client.CourseDto;
import tn.esprit.skillora.payment.client.EligibilityDto;
import tn.esprit.skillora.payment.client.UserClient;
import tn.esprit.skillora.payment.client.UserSummaryDto;
import tn.esprit.skillora.payment.config.PaymentProperties;
import tn.esprit.skillora.payment.domain.Payment;
import tn.esprit.skillora.payment.domain.PaymentMethod;
import tn.esprit.skillora.payment.domain.PaymentStatus;
import tn.esprit.skillora.payment.dto.InitiatePaymentRequest;
import tn.esprit.skillora.payment.dto.PaymentResponse;
import tn.esprit.skillora.payment.dto.PaymentStatusResponse;
import tn.esprit.skillora.payment.exception.ConflictException;
import tn.esprit.skillora.payment.exception.ForbiddenOperationException;
import tn.esprit.skillora.payment.exception.PaymentProviderException;
import tn.esprit.skillora.payment.exception.ResourceNotFoundException;
import tn.esprit.skillora.payment.exception.ServiceUnavailableException;
import tn.esprit.skillora.payment.gateway.ChargeSession;
import tn.esprit.skillora.payment.gateway.PaymentGateway;
import tn.esprit.skillora.payment.repository.InvoiceRepository;
import tn.esprit.skillora.payment.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock PaymentRepository payments;
    @Mock InvoiceRepository invoices;
    @Mock PaymentGateway gateway;
    @Mock PaymentSettlementService settlement;
    @Mock UserClient userClient;
    @Mock CourseClient courseClient;
    @Mock ClasseClient classeClient;

    private PaymentService service;
    private final InitiatePaymentRequest request =
            new InitiatePaymentRequest("u1", "Alice", 5L, "Java", null, new BigDecimal("150"), null, PaymentMethod.CARD);

    @BeforeEach
    void setUp() {
        service = new PaymentService(payments, invoices, gateway, settlement, new PaymentProperties(),
                userClient, courseClient, classeClient);
        lenient().when(userClient.getSummary("u1"))
                .thenReturn(new UserSummaryDto("u1", "Alice", "alice@test.com", "STUDENT", "ACTIVE"));
        lenient().when(courseClient.getCourseById(5L))
                .thenReturn(new CourseDto(5L, "Java", "PUBLISHED", new BigDecimal("150.00")));
    }

    @Test
    void initiateCreatesPendingPaymentWithOfficialCoursePriceAndIgnoresClientAmount() {
        InitiatePaymentRequest tampered = new InitiatePaymentRequest(
                "u1", "Alice", 5L, "Java", 3L, new BigDecimal("0.01"), null, PaymentMethod.CARD, 12L);
        when(classeClient.checkEligibility(12L, "u1")).thenReturn(new EligibilityDto(false, "PENDING_PAYMENT"));
        when(payments.existsByStudentIdAndCourseIdAndStatusIn(eq("u1"), eq(5L), any())).thenReturn(false);
        when(payments.saveAndFlush(any(Payment.class))).thenAnswer(inv -> {
            Payment p = inv.getArgument(0);
            ReflectionTestUtils.setField(p, "id", 10L);
            return p;
        });
        when(payments.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));
        when(gateway.createCharge(any())).thenReturn(new ChargeSession("SIM-1", "http://pay/SIM-1"));

        PaymentResponse response = service.initiate(tampered);

        assertEquals(PaymentStatus.PENDING, response.status());
        assertEquals(0, new BigDecimal("150.00").compareTo(response.amount()));
        assertEquals("EUR", response.currency());
        assertEquals("SIM-1", response.transactionReference());
        assertEquals("http://pay/SIM-1", response.checkoutUrl());
        assertEquals("u1", response.studentId());
    }

    @Test
    void initiateThrows403WhenUserInactive() {
        when(userClient.getSummary("u1"))
                .thenReturn(new UserSummaryDto("u1", "Alice", "alice@test.com", "STUDENT", "INACTIVE"));

        assertThrows(ForbiddenOperationException.class, () -> service.initiate(request));
        verify(payments, never()).saveAndFlush(any());
    }

    @Test
    void initiateThrows409WhenNotEligibleInClass() {
        InitiatePaymentRequest withClass = new InitiatePaymentRequest(
                "u1", "Alice", 5L, "Java", null, null, null, PaymentMethod.CARD, 12L);
        when(classeClient.checkEligibility(12L, "u1")).thenReturn(new EligibilityDto(false, "CANCELLED"));

        assertThrows(ConflictException.class, () -> service.initiate(withClass));
        verify(payments, never()).saveAndFlush(any());
    }

    @Test
    void initiateThrows503WhenCourseServiceUnavailable() {
        Request feignReq = Request.create(Request.HttpMethod.GET, "/api/v1/courses/5", Map.of(), null, StandardCharsets.UTF_8, new RequestTemplate());
        when(courseClient.getCourseById(5L))
                .thenThrow(new FeignException.ServiceUnavailable("down", feignReq, null, Map.of()));

        assertThrows(ServiceUnavailableException.class, () -> service.initiate(request));
        verify(payments, never()).saveAndFlush(any());
    }

    @Test
    void initiateRefusesASecondLivePaymentForTheSameCourse() {
        when(payments.existsByStudentIdAndCourseIdAndStatusIn(eq("u1"), eq(5L), any())).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.initiate(request));
        verify(payments, never()).saveAndFlush(any(Payment.class));
        verify(gateway, never()).createCharge(any());
    }

    @Test
    void providerFailureMarksPaymentFailedAndIsPropagated() {
        when(payments.existsByStudentIdAndCourseIdAndStatusIn(eq("u1"), eq(5L), any())).thenReturn(false);
        when(payments.saveAndFlush(any(Payment.class))).thenAnswer(inv -> {
            Payment p = inv.getArgument(0);
            ReflectionTestUtils.setField(p, "id", 10L);
            return p;
        });
        when(gateway.createCharge(any())).thenThrow(new PaymentProviderException("boom"));

        assertThrows(PaymentProviderException.class, () -> service.initiate(request));
        verify(settlement).markFailed(eq(10L), contains("boom"));
    }

    @Test
    void getStatusReturnsTheCurrentStatus() {
        Payment p = new Payment();
        ReflectionTestUtils.setField(p, "id", 7L);
        p.setStatus(PaymentStatus.SUCCESS);
        when(payments.findById(7L)).thenReturn(Optional.of(p));

        PaymentStatusResponse status = service.getStatus(7L);

        assertEquals(PaymentStatus.SUCCESS, status.status());
    }

    @Test
    void unknownPaymentIsNotFound() {
        when(payments.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.getPayment(99L));
    }
}
