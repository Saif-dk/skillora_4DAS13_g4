package tn.esprit.skillora.payment.service;

import tn.esprit.skillora.payment.domain.Invoice;
import tn.esprit.skillora.payment.domain.InvoiceStatus;
import tn.esprit.skillora.payment.domain.Payment;
import tn.esprit.skillora.payment.domain.PaymentStatus;
import tn.esprit.skillora.payment.domain.Refund;
import tn.esprit.skillora.payment.domain.RefundStatus;
import tn.esprit.skillora.payment.dto.PageResponse;
import tn.esprit.skillora.payment.dto.RefundRequest;
import tn.esprit.skillora.payment.dto.RefundResponse;
import tn.esprit.skillora.payment.exception.ConflictException;
import tn.esprit.skillora.payment.exception.ResourceNotFoundException;
import tn.esprit.skillora.payment.gateway.PaymentGateway;
import tn.esprit.skillora.payment.messaging.PaymentEventData;
import tn.esprit.skillora.payment.repository.InvoiceRepository;
import tn.esprit.skillora.payment.repository.PaymentRepository;
import tn.esprit.skillora.payment.repository.RefundRepository;
import tn.esprit.skillora.payment.security.AuthUser;
import tn.esprit.skillora.payment.security.CorrelationIdContext;
import tn.esprit.skillora.payment.security.PaymentAccessPolicy;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

@Service
public class RefundService {

    private final PaymentRepository payments;
    private final RefundRepository refunds;
    private final InvoiceRepository invoices;
    private final PaymentGateway gateway;
    private final PaymentEventOutbox eventOutbox;

    public RefundService(PaymentRepository payments, RefundRepository refunds, InvoiceRepository invoices,
                         PaymentGateway gateway, PaymentEventOutbox eventOutbox) {
        this.payments = payments;
        this.refunds = refunds;
        this.invoices = invoices;
        this.gateway = gateway;
        this.eventOutbox = eventOutbox;
    }

    @Transactional
    public RefundResponse createRequest(Long paymentId, RefundRequest request, AuthUser requester) {
        Payment payment = payments.findByIdForUpdate(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment " + paymentId + " not found"));
        if (!payment.getStudentId().equals(requester.userId())) {
            throw new AccessDeniedException("You can only request a refund for your own payment");
        }
        ensureRefundable(payment);

        BigDecimal reserved = refunds.sumAmountByPaymentAndStatus(paymentId, RefundStatus.REQUESTED);
        BigDecimal available = payment.getRemainingRefundable().subtract(
                reserved == null ? BigDecimal.ZERO : reserved);
        BigDecimal amount = request.amount() == null
                ? available
                : request.amount().setScale(2, RoundingMode.HALF_UP);
        if (available.signum() <= 0 || amount.signum() <= 0 || amount.compareTo(available) > 0) {
            throw new ConflictException("Refund request must be between 0.01 and the available refundable amount ("
                    + available + " " + payment.getCurrency() + ")");
        }

        Refund refund = new Refund();
        refund.setPayment(payment);
        refund.setAmount(amount);
        refund.setReason(request.reason());
        refund.setRequestedBy(requester.userId());
        refund.setRequestedAt(Instant.now());
        refund.setStatus(RefundStatus.REQUESTED);
        return RefundResponse.of(refunds.save(refund));
    }

    @Transactional(readOnly = true)
    public PageResponse<RefundResponse> listRequests(RefundStatus status, Pageable pageable) {
        Page<Refund> page = status == null
                ? refunds.findAll(pageable)
                : refunds.findByStatus(status, pageable);
        return PageResponse.of(page, RefundResponse::of);
    }

    @Transactional(readOnly = true)
    public RefundResponse getRequest(Long refundId) {
        Refund refund = findRefund(refundId);
        return RefundResponse.of(refund);
    }

    @Transactional(readOnly = true)
    public PageResponse<RefundResponse> listPaymentRefunds(
            Long paymentId, AuthUser requester, Pageable pageable) {
        Payment payment = payments.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment " + paymentId + " not found"));
        PaymentAccessPolicy.requireOwnerOrAdmin(payment.getStudentId(), requester,
                "You can only view refunds for your own payment");
        return PageResponse.of(refunds.findByPayment_Id(paymentId, pageable), RefundResponse::of);
    }

    @Transactional
    public RefundResponse approve(Long refundId, String adminId) {
        Refund initial = findRefund(refundId);
        Payment payment = payments.findByIdForUpdate(initial.getPayment().getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Payment " + initial.getPayment().getId() + " not found"));
        Refund refund = refunds.findByIdForUpdate(refundId)
                .orElseThrow(() -> new ResourceNotFoundException("Refund request " + refundId + " not found"));
        ensurePending(refund);
        ensureRefundable(payment);

        BigDecimal reserved = refunds.sumAmountByPaymentAndStatus(payment.getId(), RefundStatus.REQUESTED);
        BigDecimal remaining = payment.getRemainingRefundable();
        if (reserved != null && reserved.compareTo(remaining) > 0
                || refund.getAmount().compareTo(remaining) > 0) {
            throw new ConflictException("The remaining refundable balance changed; review this request");
        }

        refund.setDecidedBy(adminId);
        refund.setDecidedAt(Instant.now());
        String correlationId = CorrelationIdContext.currentOrNew();
        try {
            gateway.refund(payment.getTransactionReference(), "refund:" + refundId,
                    correlationId,
                    refund.getAmount(), payment.getCurrency());
        } catch (tn.esprit.skillora.payment.exception.PaymentProviderException e) {
            refund.setStatus(RefundStatus.FAILED);
            refund.setDecisionReason("Payment provider failed to process the refund");
            refunds.save(refund);
            return RefundResponse.of(refund);
        }

        refund.setStatus(RefundStatus.COMPLETED);
        refund.setRefundDate(Instant.now());
        refunds.save(refund);

        payment.setRefundedAmount(payment.getRefundedAmount().add(refund.getAmount()));
        boolean fullyRefunded = payment.getRefundedAmount().compareTo(payment.getAmount()) >= 0;
        payment.setStatus(fullyRefunded ? PaymentStatus.REFUNDED : PaymentStatus.PARTIALLY_REFUNDED);
        payments.save(payment);

        if (fullyRefunded) {
            invoices.findByPaymentId(payment.getId())
                    .ifPresent((Invoice invoice) -> invoice.setStatus(InvoiceStatus.REFUNDED));
        }

        eventOutbox.enqueue("PaymentRefunded", "payment.refunded",
                new PaymentEventData.PaymentRefunded(
                        String.valueOf(payment.getId()),
                        String.valueOf(refund.getId()),
                        payment.getStudentId(),
                        payment.getEnrollmentId(),
                        fullyRefunded ? "FULL" : "PARTIAL",
                        refund.getAmount(),
                        payment.getCurrency()),
                correlationId);

        return RefundResponse.of(refund);
    }

    @Transactional
    public RefundResponse reject(Long refundId, String adminId, String reason) {
        Refund initial = findRefund(refundId);
        payments.findByIdForUpdate(initial.getPayment().getId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Payment " + initial.getPayment().getId() + " not found"));
        Refund refund = refunds.findByIdForUpdate(refundId)
                .orElseThrow(() -> new ResourceNotFoundException("Refund request " + refundId + " not found"));
        ensurePending(refund);
        refund.setStatus(RefundStatus.REJECTED);
        refund.setDecidedBy(adminId);
        refund.setDecisionReason(reason);
        refund.setDecidedAt(Instant.now());
        return RefundResponse.of(refunds.save(refund));
    }

    private Refund findRefund(Long refundId) {
        return refunds.findById(refundId)
                .orElseThrow(() -> new ResourceNotFoundException("Refund request " + refundId + " not found"));
    }

    private void ensurePending(Refund refund) {
        if (refund.getStatus() != RefundStatus.REQUESTED) {
            throw new ConflictException("Only a requested refund can be approved or rejected");
        }
    }

    private void ensureRefundable(Payment payment) {
        if (payment.getStatus() != PaymentStatus.SUCCESS
                && payment.getStatus() != PaymentStatus.PARTIALLY_REFUNDED) {
            throw new ConflictException("A refund can only be requested for a successful payment (current status: "
                    + payment.getStatus() + ")");
        }
    }
}
