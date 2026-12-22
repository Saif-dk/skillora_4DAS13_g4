package tn.esprit.skillora.payment.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.skillora.payment.domain.Invoice;
import tn.esprit.skillora.payment.domain.Payment;
import tn.esprit.skillora.payment.domain.PaymentStatus;
import tn.esprit.skillora.payment.domain.Refund;
import tn.esprit.skillora.payment.messaging.UserDeletionRequestedEvent;
import tn.esprit.skillora.payment.repository.InvoiceRepository;
import tn.esprit.skillora.payment.repository.PaymentRepository;
import tn.esprit.skillora.payment.repository.ProcessedEventRepository;
import tn.esprit.skillora.payment.repository.RefundRepository;

@Service
public class UserDeletionLifecycleService {

    public static final String CONSUMER = "payment";

    private final PaymentRepository payments;
    private final InvoiceRepository invoices;
    private final RefundRepository refunds;
    private final ProcessedEventRepository processedEvents;
    private final PaymentEventOutbox eventOutbox;

    public UserDeletionLifecycleService(PaymentRepository payments,
                                        InvoiceRepository invoices,
                                        RefundRepository refunds,
                                        ProcessedEventRepository processedEvents,
                                        PaymentEventOutbox eventOutbox) {
        this.payments = payments;
        this.invoices = invoices;
        this.refunds = refunds;
        this.processedEvents = processedEvents;
        this.eventOutbox = eventOutbox;
    }

    @Transactional
    public void handleDeletionRequested(UserDeletionRequestedEvent event) {
        validate(event);
        if (processedEvents.insertIfAbsent(event.eventId(), CONSUMER) == 0) {
            // The processed-event insert and completion outbox insert participate in the
            // same SQL transaction. A committed marker therefore already has its outbox row.
            return;
        }

        String userId = event.data().userId();
        for (Payment payment : payments.findByStudentId(userId)) {
            if (payment.getStatus() == PaymentStatus.PENDING) {
                payment.setStatus(PaymentStatus.FAILED);
                payment.setFailureReason("CANCELLED_BY_ACCOUNT_DELETION");
            }
            payment.setStudentName("DELETED_USER");
            payments.save(payment);
        }
        for (Invoice invoice : invoices.findByStudentId(userId)) {
            invoice.setStudentId("DELETED_USER");
            invoices.save(invoice);
        }
        for (Refund refund : refunds.findByRequestedBy(userId)) {
            refund.setRequestedBy("DELETED_USER");
            refunds.save(refund);
        }
        for (Refund refund : refunds.findByDecidedBy(userId)) {
            refund.setDecidedBy("DELETED_USER");
            refunds.save(refund);
        }

        enqueueCompletion(event);
    }

    private void validate(UserDeletionRequestedEvent event) {
        if (event == null
                || event.eventId() == null
                || !"UserDeletionRequested".equals(event.eventType())
                || event.eventVersion() != 1
                || event.data() == null
                || event.data().userId() == null || event.data().userId().isBlank()
                || event.data().deletionRequestId() == null
                || event.data().deletionRequestId().isBlank()) {
            throw new IllegalArgumentException("Malformed UserDeletionRequested event");
        }
    }

    private void enqueueCompletion(UserDeletionRequestedEvent event) {
        eventOutbox.enqueue(
                "UserDeletionCompleted",
                "user.deletion.completed",
                new PaymentDeletionCompleted(
                        event.data().userId(),
                        event.data().deletionRequestId(),
                        "payment"),
                event.correlationId());
    }

    private record PaymentDeletionCompleted(
            String userId,
            String deletionRequestId,
            String serviceName
    ) {}
}
