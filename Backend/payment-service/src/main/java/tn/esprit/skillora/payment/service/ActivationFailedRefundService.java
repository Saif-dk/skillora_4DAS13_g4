
package tn.esprit.skillora.payment.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.skillora.payment.domain.Payment;
import tn.esprit.skillora.payment.domain.PaymentStatus;
import tn.esprit.skillora.payment.domain.Refund;
import tn.esprit.skillora.payment.domain.RefundStatus;
import tn.esprit.skillora.payment.exception.ConflictException;
import tn.esprit.skillora.payment.exception.ResourceNotFoundException;
import tn.esprit.skillora.payment.messaging.EnrollmentActivationFailedEvent;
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

    public ActivationFailedRefundService(
            ProcessedEventRepository processedEvents,
            PaymentRepository payments,
            RefundRepository refunds
    ) {
        this.processedEvents = processedEvents;
        this.payments = payments;
        this.refunds = refunds;
    }

    /**
     * If enrollment activation fails, create a refund request
     * for the administrator to review.
     *
     * No money is transferred automatically.
     */
    @Transactional
    public void refundIfActivationFailed(
            EnrollmentActivationFailedEvent event
    ) {
        if (event == null
                || event.eventId() == null
                || !"EnrollmentActivationFailed".equals(event.eventType())
                || event.eventVersion() != 1
                || event.data() == null
                || event.correlationId() == null
                || event.correlationId().isBlank()) {
            throw new IllegalArgumentException(
                    "Invalid enrollment.activation_failed event envelope"
            );
        }

        if (processedEvents.insertIfAbsent(
                event.eventId(),
                CONSUMER
        ) == 0) {
            return;
        }

        Long paymentId = parseId(
                event.data().paymentId(),
                "paymentId"
        );

        String enrollmentId = requireId(
                event.data().enrollmentId(),
                "enrollmentId"
        );

        Payment payment = payments.findByIdForUpdate(paymentId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Payment " + paymentId + " not found"
                        )
                );

        if (!enrollmentId.equals(payment.getEnrollmentId())) {
            throw new ConflictException(
                    "Activation failure does not match the payment enrollment"
            );
        }

        if (payment.getStatus() == PaymentStatus.REFUNDED) {
            return;
        }

        if (payment.getStatus() != PaymentStatus.SUCCESS
                && payment.getStatus() != PaymentStatus.PARTIALLY_REFUNDED) {
            throw new ConflictException(
                    "Only an approved payment can be refunded after activation failure"
            );
        }

        BigDecimal reserved = refunds.sumAmountByPaymentAndStatus(
                paymentId,
                RefundStatus.REQUESTED
        );

        BigDecimal alreadyReserved = reserved == null
                ? BigDecimal.ZERO
                : reserved;

        BigDecimal amount = payment.getRemainingRefundable()
                .subtract(alreadyReserved);

        if (amount.signum() <= 0) {
            return;
        }

        String reason = "Enrollment activation failed";

        if (event.data().reason() != null
                && !event.data().reason().isBlank()) {
            reason += ": " + event.data().reason();
        }

        if (reason.length() > 500) {
            reason = reason.substring(0, 500);
        }

        Instant now = Instant.now();

        Refund refund = new Refund();
        refund.setPayment(payment);
        refund.setAmount(amount);
        refund.setReason(reason);
        refund.setRequestedBy("system");
        refund.setRequestedAt(now);
        refund.setStatus(RefundStatus.REQUESTED);

        refunds.save(refund);
    }

    private static Long parseId(String value, String field) {
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException | NullPointerException exception) {
            throw new IllegalArgumentException(
                    "Invalid " + field + " in activation failure event",
                    exception
            );
        }
    }

    private static String requireId(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    "Invalid " + field + " in activation failure event"
            );
        }

        return value;
    }
}
