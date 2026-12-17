package tn.esprit.skillora.payment.event;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentSucceededPayload(
        Long paymentId,
        Long enrollmentId,
        String studentId,
        Long courseId,
        BigDecimal amount,
        String currency,
        Instant occurredAt
) {
}
