
package tn.esprit.skillora.payment.service;

import tn.esprit.skillora.payment.domain.Payment;
import tn.esprit.skillora.payment.domain.PaymentStatus;
import tn.esprit.skillora.payment.exception.ConflictException;
import tn.esprit.skillora.payment.exception.ResourceNotFoundException;
import tn.esprit.skillora.payment.messaging.PaymentEventData;
import tn.esprit.skillora.payment.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class PaymentSettlementService {

    private static final int MAX_REASON_LENGTH = 500;

    private final PaymentRepository payments;
    private final InvoiceService invoiceService;
    private final PaymentEventOutbox eventOutbox;

    public PaymentSettlementService(
            PaymentRepository payments,
            InvoiceService invoiceService,
            PaymentEventOutbox eventOutbox
    ) {
        this.payments = payments;
        this.invoiceService = invoiceService;
        this.eventOutbox = eventOutbox;
    }

    /**
     * Admin approves a payment request.
     * The admin should verify the payment outside the application first.
     */
    @Transactional
    public void approve(Long paymentId) {
        Payment payment = payments.findByIdForUpdate(paymentId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Payment " + paymentId + " not found"
                        )
                );

        ensurePending(payment);

        payment.setStatus(PaymentStatus.SUCCESS);
        payment.setPaymentDate(Instant.now());

        payments.save(payment);

        // Generate invoice only after admin approval.
        invoiceService.issueFor(payment);

        eventOutbox.enqueue(
                "PaymentSucceeded",
                "payment.succeeded",
                new PaymentEventData.PaymentSucceeded(
                        String.valueOf(payment.getId()),
                        payment.getStudentId(),
                        payment.getCourseId(),
                        payment.getEnrollmentId(),
                        payment.getAmount(),
                        payment.getCurrency()
                )
        );
    }

    /**
     * Admin rejects a payment request.
     */
    @Transactional
    public void reject(Long paymentId, String reason) {
        Payment payment = payments.findByIdForUpdate(paymentId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Payment " + paymentId + " not found"
                        )
                );

        ensurePending(payment);

        String safeReason = reason == null ? "" : reason.trim();

        if (safeReason.length() > MAX_REASON_LENGTH) {
            safeReason = safeReason.substring(0, MAX_REASON_LENGTH);
        }

        payment.setStatus(PaymentStatus.FAILED);
        payment.setFailureReason(safeReason);

        payments.save(payment);

        eventOutbox.enqueue(
                "PaymentFailed",
                "payment.failed",
                new PaymentEventData.PaymentFailed(
                        String.valueOf(payment.getId()),
                        payment.getStudentId(),
                        payment.getCourseId(),
                        payment.getEnrollmentId(),
                        "ADMIN_REJECTED"
                )
        );
    }

    private void ensurePending(Payment payment) {
        if (payment.getStatus() != PaymentStatus.PENDING) {
            throw new ConflictException(
                    "Only pending payment requests can be approved or rejected"
            );
        }
    }
}
