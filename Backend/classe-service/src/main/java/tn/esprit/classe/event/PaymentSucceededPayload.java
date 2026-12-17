package tn.esprit.classe.event;

import java.math.BigDecimal;

public record PaymentSucceededPayload(
        String paymentId,
        Long enrollmentId,
        String studentId,
        Long courseId,
        BigDecimal amount,
        String currency
) {
}
