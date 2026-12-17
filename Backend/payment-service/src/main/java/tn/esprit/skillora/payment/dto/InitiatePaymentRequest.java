package tn.esprit.skillora.payment.dto;

import tn.esprit.skillora.payment.domain.PaymentMethod;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Body of POST /api/payments. Card data is never sent here: the student pays on the provider's page. */
public record InitiatePaymentRequest(
        @Size(max = 64) String studentId,
        @Size(max = 255) String studentName,
        @NotNull Long courseId,
        @Size(max = 255) String courseTitle,
        Long enrollmentId,
        @Positive @Digits(integer = 10, fraction = 2) BigDecimal amount,
        @Pattern(regexp = "[A-Za-z]{3}") String currency,
        @NotNull PaymentMethod paymentMethod,
        Long classId) {

    public InitiatePaymentRequest(
            String studentId,
            String studentName,
            Long courseId,
            String courseTitle,
            Long enrollmentId,
            BigDecimal amount,
            String currency,
            PaymentMethod paymentMethod) {
        this(studentId, studentName, courseId, courseTitle, enrollmentId, amount, currency, paymentMethod, null);
    }
}
