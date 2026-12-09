package tn.esprit.skillora.payment.messaging;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CoursePaymentSucceededEvent(
        String eventId,
        Long paymentId,
        Long enrollmentId,
        String studentId,
        Long courseId,
        BigDecimal amount,
        String currency,
        LocalDateTime occurredAt
) {
}
