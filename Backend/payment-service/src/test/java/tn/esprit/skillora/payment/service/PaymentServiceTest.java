package tn.esprit.skillora.payment.service;

import tn.esprit.skillora.payment.config.PaymentProperties;
import tn.esprit.skillora.payment.client.PaymentCheckResponse;
import tn.esprit.skillora.payment.client.CourseInfo;
import tn.esprit.skillora.payment.domain.Payment;
import tn.esprit.skillora.payment.domain.PaymentMethod;
import tn.esprit.skillora.payment.domain.PaymentStatus;
import tn.esprit.skillora.payment.dto.InitiatePaymentRequest;
import tn.esprit.skillora.payment.dto.PaymentResponse;
import tn.esprit.skillora.payment.dto.PaymentStatusResponse;
import org.springframework.security.access.AccessDeniedException;
import tn.esprit.skillora.payment.exception.ConflictException;
import tn.esprit.skillora.payment.exception.PaymentProviderException;
import tn.esprit.skillora.payment.exception.ResourceNotFoundException;
import tn.esprit.skillora.payment.gateway.ChargeSession;
import tn.esprit.skillora.payment.gateway.PaymentGateway;
import tn.esprit.skillora.payment.repository.InvoiceRepository;
import tn.esprit.skillora.payment.repository.PaymentRepository;
import tn.esprit.skillora.payment.security.AuthUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock PaymentRepository payments;
    @Mock InvoiceRepository invoices;
    @Mock PaymentGateway gateway;
    @Mock PaymentSettlementService settlement;
    @Mock CourseCommunicationService courseCommunication;
    @Mock ClassroomCommunicationService classroomCommunication;

    private PaymentService service;
    private final InitiatePaymentRequest request =
            new InitiatePaymentRequest("u1", "Alice", "5", "Untrusted title", "20",
                    new BigDecimal("150"), null, PaymentMethod.CARD);
    private final AuthUser owner = new AuthUser("u1", "alice@example.test", "STUDENT");

    @BeforeEach
    void setUp() {
        service = new PaymentService(payments, invoices, gateway, settlement, new PaymentProperties(),
                courseCommunication, classroomCommunication);
    }

    @Test
    void initiateCreatesPendingPaymentAndOpensItAtTheProvider() {
        stubPublishedCourse();
        when(payments.existsByStudentIdAndCourseIdAndStatusIn(eq("u1"), eq("5"), any())).thenReturn(false);
        when(payments.saveAndFlush(any(Payment.class))).thenAnswer(inv -> {
            Payment p = inv.getArgument(0);
            ReflectionTestUtils.setField(p, "id", 10L);
            return p;
        });
        when(payments.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));
        when(gateway.createCharge(any())).thenReturn(new ChargeSession("SIM-1", "http://pay/SIM-1"));

        PaymentResponse response = service.initiate(request, owner, "checkout-1");

        assertEquals(PaymentStatus.PENDING, response.status());
        assertEquals(0, new BigDecimal("150.00").compareTo(response.amount()));
        assertEquals("EUR", response.currency());
        assertEquals("SIM-1", response.transactionReference());
        assertEquals("http://pay/SIM-1", response.checkoutUrl());
        assertEquals("u1", response.studentId());
        assertEquals("Java", response.courseTitle());
    }

    @Test
    void initiateRefusesASecondLivePaymentForTheSameCourse() {
        stubPublishedCourse();
        when(payments.existsByStudentIdAndCourseIdAndStatusIn(eq("u1"), eq("5"), any())).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.initiate(request, owner, "checkout-2"));
        verify(payments, never()).saveAndFlush(any(Payment.class));
        verify(gateway, never()).createCharge(any());
    }

    @Test
    void providerFailureMarksPaymentFailedAndIsPropagated() {
        stubPublishedCourse();
        when(payments.existsByStudentIdAndCourseIdAndStatusIn(eq("u1"), eq("5"), any())).thenReturn(false);
        when(payments.saveAndFlush(any(Payment.class))).thenAnswer(inv -> {
            Payment p = inv.getArgument(0);
            ReflectionTestUtils.setField(p, "id", 10L);
            return p;
        });
        when(gateway.createCharge(any())).thenThrow(new PaymentProviderException("boom"));

        assertThrows(PaymentProviderException.class, () -> service.initiate(request, owner, "checkout-3"));
        verify(settlement).markFailed(eq(10L), contains("boom"), eq("PROVIDER_ERROR"));
    }

    @Test
    void getStatusReturnsTheCurrentStatus() {
        Payment p = new Payment();
        ReflectionTestUtils.setField(p, "id", 7L);
        p.setStudentId("u1");
        p.setStatus(PaymentStatus.SUCCESS);
        when(payments.findById(7L)).thenReturn(Optional.of(p));

        PaymentStatusResponse status = service.getStatus(7L, owner);

        assertEquals(PaymentStatus.SUCCESS, status.status());
    }

    @Test
    void initiateRejectsPaymentForAnotherStudent() {
        assertThrows(AccessDeniedException.class, () -> service.initiate(request,
                new AuthUser("u2", "bob@example.test", "STUDENT"), "checkout-6"));
        verify(payments, never()).saveAndFlush(any(Payment.class));
        verify(gateway, never()).createCharge(any());
    }

    @Test
    void initiateRejectsUnpublishedCourse() {
        stubClassroomCheck();
        when(courseCommunication.getCourse("5"))
                .thenReturn(new CourseInfo("5", "Java", "DRAFT", new BigDecimal("150.00"), "EUR"));

        assertThrows(ConflictException.class, () -> service.initiate(request, owner, "checkout-4"));
        verify(payments, never()).saveAndFlush(any(Payment.class));
        verify(gateway, never()).createCharge(any());
    }

    @Test
    void initiateRejectsAmountThatDoesNotMatchCoursePrice() {
        stubClassroomCheck();
        when(courseCommunication.getCourse("5"))
                .thenReturn(new CourseInfo("5", "Java", "PUBLISHED", new BigDecimal("49.99"), "EUR"));

        assertThrows(ConflictException.class, () -> service.initiate(request, owner, "checkout-5"));
        verify(payments, never()).saveAndFlush(any(Payment.class));
        verify(gateway, never()).createCharge(any());
    }

    @Test
    void initiateRejectsCurrencyThatDoesNotMatchCourseCurrency() {
        stubClassroomCheck();
        when(courseCommunication.getCourse("5"))
                .thenReturn(new CourseInfo("5", "Java", "PUBLISHED", new BigDecimal("150.00"), "USD"));

        assertThrows(ConflictException.class, () -> service.initiate(request, owner, "checkout-currency"));
        verify(payments, never()).saveAndFlush(any(Payment.class));
        verify(gateway, never()).createCharge(any());
    }

    private void stubPublishedCourse() {
        stubClassroomCheck();
        when(courseCommunication.getCourse("5"))
                .thenReturn(new CourseInfo("5", "Java", "PUBLISHED", new BigDecimal("150.00"), "EUR"));
    }

    private void stubClassroomCheck() {
        when(classroomCommunication.checkEnrollment("20", "u1", "5"))
                .thenReturn(new PaymentCheckResponse(true, true, "PENDING_PAYMENT", "5", "1", true));
    }

    @Test
    void repeatedIdempotencyKeyReturnsTheOriginalCheckoutWithoutChargingAgain() {
        stubPublishedCourse();
        when(payments.existsByStudentIdAndCourseIdAndStatusIn(eq("u1"), eq("5"), any())).thenReturn(false);
        AtomicReference<Payment> created = new AtomicReference<>();
        when(payments.findByStudentIdAndIdempotencyKey("u1", "same-key"))
                .thenAnswer(invocation -> Optional.ofNullable(created.get()));
        when(payments.saveAndFlush(any(Payment.class))).thenAnswer(invocation -> {
            Payment payment = invocation.getArgument(0);
            ReflectionTestUtils.setField(payment, "id", 12L);
            created.set(payment);
            return payment;
        });
        when(payments.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(gateway.createCharge(any())).thenReturn(new ChargeSession("SIM-2", "http://pay/SIM-2"));

        PaymentResponse first = service.initiate(request, owner, "same-key");
        PaymentResponse repeated = service.initiate(request, owner, "same-key");

        assertEquals(first.id(), repeated.id());
        assertEquals(first.checkoutUrl(), repeated.checkoutUrl());
        verify(gateway, org.mockito.Mockito.times(1)).createCharge(any());
    }

    @Test
    void reusingAnIdempotencyKeyForDifferentRequestIsRejected() {
        Payment existing = new Payment();
        existing.setStudentId("u1");
        existing.setIdempotencyKey("same-key");
        existing.setRequestFingerprint("different-request");
        when(payments.findByStudentIdAndIdempotencyKey("u1", "same-key"))
                .thenReturn(Optional.of(existing));

        assertThrows(ConflictException.class, () -> service.initiate(request, owner, "same-key"));
        verify(gateway, never()).createCharge(any());
    }

    @Test
    void adminCanReadAnotherStudentsPayment() {
        Payment payment = new Payment();
        ReflectionTestUtils.setField(payment, "id", 7L);
        payment.setStudentId("u1");
        payment.setStatus(PaymentStatus.SUCCESS);
        when(payments.findById(7L)).thenReturn(Optional.of(payment));
        when(invoices.findByPaymentId(7L)).thenReturn(Optional.empty());

        PaymentResponse response = service.getPayment(7L,
                new AuthUser("admin-1", "admin@example.test", "ADMIN"));

        assertEquals("u1", response.studentId());
    }

    @Test
    void nonOwnerCannotReadPayment() {
        Payment payment = new Payment();
        ReflectionTestUtils.setField(payment, "id", 7L);
        payment.setStudentId("u1");
        when(payments.findById(7L)).thenReturn(Optional.of(payment));

        assertThrows(AccessDeniedException.class, () -> service.getPayment(7L,
                new AuthUser("u2", "bob@example.test", "STUDENT")));
    }

    @Test
    void unknownPaymentIsNotFound() {
        when(payments.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.getPayment(99L, owner));
    }
}
