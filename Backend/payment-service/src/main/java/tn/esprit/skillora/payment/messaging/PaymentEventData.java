package tn.esprit.skillora.payment.messaging;

import java.math.BigDecimal;

public final class PaymentEventData {

    private PaymentEventData() {
    }

    public record PaymentSucceeded(
            String paymentId,
            String studentId,
            String courseId,
            String enrollmentId,
            BigDecimal amount,
            String currency
    ) {
    }

    public record PaymentFailed(
            String paymentId,
            String studentId,
            String courseId,
            String enrollmentId,
            String reasonCode
    ) {
    }

    public record PaymentRefunded(
            String paymentId,
            String refundId,
            String studentId,
            String enrollmentId,
            String refundType,
            BigDecimal amount,
            String currency
    ) {
    }
}
