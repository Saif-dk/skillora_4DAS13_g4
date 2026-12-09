package tn.esprit.skillora.payment.messaging;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentSucceededDomainEvent(
        String eventId,
        Long paymentId,
        Long enrollmentId,
        String studentId,
        Long courseId,
        BigDecimal amount,
        String currency,
        Instant occurredAt
) {
}
