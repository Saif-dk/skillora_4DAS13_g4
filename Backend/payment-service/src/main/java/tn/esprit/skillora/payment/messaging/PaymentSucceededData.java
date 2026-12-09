package tn.esprit.skillora.payment.messaging;

import java.math.BigDecimal;

public record PaymentSucceededData(
        String paymentId,
        Long enrollmentId,
        String studentId,
        BigDecimal amount,
        String currency
) {
}
