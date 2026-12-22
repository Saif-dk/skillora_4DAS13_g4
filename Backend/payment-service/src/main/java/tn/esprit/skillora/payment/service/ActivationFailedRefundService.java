package tn.esprit.skillora.payment.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.skillora.payment.domain.Invoice;
import tn.esprit.skillora.payment.domain.InvoiceStatus;
import tn.esprit.skillora.payment.domain.Payment;
import tn.esprit.skillora.payment.domain.PaymentStatus;
import tn.esprit.skillora.payment.domain.ProcessedEvent;
import tn.esprit.skillora.payment.domain.Refund;
import tn.esprit.skillora.payment.domain.RefundStatus;
import tn.esprit.skillora.payment.exception.ConflictException;
import tn.esprit.skillora.payment.exception.ResourceNotFoundException;
import tn.esprit.skillora.payment.gateway.PaymentGateway;
import tn.esprit.skillora.payment.messaging.EnrollmentActivationFailedEvent;
import tn.esprit.skillora.payment.messaging.PaymentEventData;
import tn.esprit.skillora.payment.repository.InvoiceRepository;
import tn.esprit.skillora.payment.repository.PaymentRepository;
import tn.esprit.skillora.payment.repository.ProcessedEventRepository;
import tn.esprit.skillora.payment.repository.RefundRepository;

import java.math.BigDecimal;
import java.time.Instant;

@Service
public class ActivationFailedRefundService {

    private static final String CONSUMER = "payment-service";

    private final ProcessedEventRepository processedEvents;
    private final PaymentRepository payments;
    private final RefundRepository refunds;
    private final InvoiceRepository invoices;
    private final PaymentGateway gateway;
    private final PaymentEventOutbox eventOutbox;

    public ActivationFailedRefundService(ProcessedEventRepository processedEvents,
                                         PaymentRepository payments,
                                         RefundRepository refunds,
                                         InvoiceRepository invoices,
                                         PaymentGateway gateway,
                                         PaymentEventOutbox eventOutbox) {
        this.processedEvents = processedEvents;
        this.payments = payments;
        this.refunds = refunds;
        this.invoices = invoices;
        this.gateway = gateway;
        this.eventOutbox = eventOutbox;
    }

    @Transactional
    public void refundIfActivationFailed(EnrollmentActivationFailedEvent event) {
        if (event == null || event.eventId() == null || !"EnrollmentActivationFailed".equals(event.eventType())
                || event.eventVersion() != 1 || event.data() == null
                || event.correlationId() == null || event.correlationId().isBlank()) {
            throw new IllegalArgumentException("Invalid enrollment.activation_failed event envelope");
        }
        if (processedEvents.insertIfAbsent(event.eventId(), CONSUMER) == 0) {
            return;
        }

        Long paymentId = parseId(event.data().paymentId(), "paymentId");
        String enrollmentId = requireId(event.data().enrollmentId(), "enrollmentId");
        Payment payment = payments.findByIdForUpdate(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment " + paymentId + " not found"));
        if (!enrollmentId.equals(payment.getEnrollmentId())) {
            throw new ConflictException("Activation failure does not match the payment enrollment");
        }
        if (payment.getStatus() == PaymentStatus.REFUNDED) {
            return;
        }
        if (payment.getStatus() != PaymentStatus.SUCCESS
                && payment.getStatus() != PaymentStatus.PARTIALLY_REFUNDED) {
            throw new ConflictException("Only a settled payment can be automatically refunded");
        }

        BigDecimal amount = payment.getRemainingRefundable();
        if (amount.signum() <= 0) {
            return;
        }
        String idempotencyKey = "activation-failed:" + event.eventId();
        gateway.refund(payment.getTransactionReference(), idempotencyKey, event.correlationId(),
                amount, payment.getCurrency());

        Instant now = Instant.now();
        Refund refund = new Refund();
        refund.setPayment(payment);
        refund.setAmount(amount);
        refund.setReason("Enrollment activation failed");
        refund.setRequestedBy("system");
        refund.setRequestedAt(now);
        refund.setStatus(RefundStatus.COMPLETED);
        refund.setDecidedBy("system");
        refund.setDecisionReason(event.data().reason());
        refund.setDecidedAt(now);
        refund.setRefundDate(now);
        refund = refunds.saveAndFlush(refund);

        payment.setRefundedAmount(payment.getRefundedAmount().add(amount));
        payment.setStatus(PaymentStatus.REFUNDED);
        payments.save(payment);
        invoices.findByPaymentId(paymentId).ifPresent(invoice -> invoice.setStatus(InvoiceStatus.REFUNDED));

        eventOutbox.enqueue("PaymentRefunded", "payment.refunded",
                new PaymentEventData.PaymentRefunded(
                        String.valueOf(paymentId),
                        String.valueOf(refund.getId()),
                        payment.getStudentId(),
                        enrollmentId,
                        "FULL",
                        amount,
                        payment.getCurrency()),
                event.correlationId());
    }

    private static Long parseId(String value, String field) {
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException | NullPointerException exception) {
            throw new IllegalArgumentException("Invalid " + field + " in activation failure event", exception);
        }
    }

    private static String requireId(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Invalid " + field + " in activation failure event");
        }
        return value;
    }
}
