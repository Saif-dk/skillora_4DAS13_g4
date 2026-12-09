package tn.esprit.skillora.payment.dto;

import tn.esprit.skillora.payment.domain.PaymentStatus;
import tn.esprit.skillora.payment.domain.Refund;
import tn.esprit.skillora.payment.domain.RefundStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record RefundResponse(
        Long id,
        Long paymentId,
        BigDecimal amount,
        String reason,
        RefundStatus status,
        String requestedBy,
        Instant requestedAt,
        String decidedBy,
        String decisionReason,
        Instant decidedAt,
        Instant refundDate,
        PaymentStatus paymentStatus,
        BigDecimal totalRefunded) {

    public static RefundResponse of(Refund refund) {
        return new RefundResponse(
                refund.getId(),
                refund.getPayment().getId(),
                refund.getAmount(),
                refund.getReason(),
                refund.getStatus(),
                refund.getRequestedBy(),
                refund.getRequestedAt(),
                refund.getDecidedBy(),
                refund.getDecisionReason(),
                refund.getDecidedAt(),
                refund.getRefundDate(),
                refund.getPayment().getStatus(),
                refund.getPayment().getRefundedAmount()
        );
    }
}
