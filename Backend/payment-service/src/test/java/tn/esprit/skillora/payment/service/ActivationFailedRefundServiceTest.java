package tn.esprit.skillora.payment.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.test.util.ReflectionTestUtils;
import tn.esprit.skillora.payment.domain.Payment;
import tn.esprit.skillora.payment.domain.PaymentStatus;
import tn.esprit.skillora.payment.domain.Refund;
import tn.esprit.skillora.payment.messaging.EnrollmentActivationFailedEvent;
import tn.esprit.skillora.payment.messaging.PaymentEventData;
import tn.esprit.skillora.payment.repository.InvoiceRepository;
import tn.esprit.skillora.payment.repository.PaymentRepository;
import tn.esprit.skillora.payment.repository.ProcessedEventRepository;
import tn.esprit.skillora.payment.repository.RefundRepository;
import tn.esprit.skillora.payment.gateway.PaymentGateway;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ActivationFailedRefundServiceTest {

    @Mock ProcessedEventRepository processedEvents;
    @Mock PaymentRepository payments;
    @Mock RefundRepository refunds;
    @Mock InvoiceRepository invoices;
    @Mock PaymentGateway gateway;
    @Mock PaymentEventOutbox eventOutbox;

    private ActivationFailedRefundService service;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        service = new ActivationFailedRefundService(
                processedEvents, payments, refunds, invoices, gateway, eventOutbox);
    }

    @Test
    void activationFailureRefundsOnceAndEnqueuesTheRefundEventAtomically() {
        UUID eventId = UUID.randomUUID();
        Payment payment = successfulPayment();
        when(processedEvents.insertIfAbsent(eventId, "payment-service")).thenReturn(1);
        when(payments.findByIdForUpdate(10L)).thenReturn(Optional.of(payment));
        when(refunds.saveAndFlush(any(Refund.class))).thenAnswer(invocation -> {
            Refund refund = invocation.getArgument(0);
            ReflectionTestUtils.setField(refund, "id", 30L);
            return refund;
        });
        when(invoices.findByPaymentId(10L)).thenReturn(Optional.empty());

        service.refundIfActivationFailed(event(eventId));

        assertEquals(PaymentStatus.REFUNDED, payment.getStatus());
        assertEquals(new BigDecimal("49.99"), payment.getRefundedAmount());
        verify(gateway).refund("provider-ref", "activation-failed:" + eventId, "correlation-1",
                new BigDecimal("49.99"), "EUR");
        verify(eventOutbox).enqueue(eq("PaymentRefunded"), eq("payment.refunded"),
                any(PaymentEventData.PaymentRefunded.class), eq("correlation-1"));
    }

    @Test
    void duplicateActivationFailureIsAcknowledgedWithoutASecondRefund() {
        UUID eventId = UUID.randomUUID();
        when(processedEvents.insertIfAbsent(eventId, "payment-service")).thenReturn(0);

        service.refundIfActivationFailed(event(eventId));

        verifyNoInteractions(payments, refunds, invoices, gateway, eventOutbox);
    }

    private static Payment successfulPayment() {
        Payment payment = new Payment();
        ReflectionTestUtils.setField(payment, "id", 10L);
        payment.setStudentId("student-1");
        payment.setCourseId("course-1");
        payment.setEnrollmentId("enrollment-1");
        payment.setAmount(new BigDecimal("49.99"));
        payment.setRefundedAmount(BigDecimal.ZERO);
        payment.setCurrency("EUR");
        payment.setTransactionReference("provider-ref");
        payment.setStatus(PaymentStatus.SUCCESS);
        return payment;
    }

    private static EnrollmentActivationFailedEvent event(UUID eventId) {
        return new EnrollmentActivationFailedEvent(
                eventId, "EnrollmentActivationFailed", 1, Instant.now(),
                "skillora-classroom-service", "correlation-1",
                new EnrollmentActivationFailedEvent.Data("10", "enrollment-1", "ENROLLMENT_EXPIRED"));
    }
}
