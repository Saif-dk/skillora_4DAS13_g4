package tn.esprit.skillora.payment.dto;

import tn.esprit.skillora.payment.domain.PaymentMethod;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Body of POST /api/payments. Card data is never sent here: the student pays on the provider's page. */
public record InitiatePaymentRequest(
        @NotBlank @Size(max = 64) String studentId,
        @Size(max = 255) String studentName,
        @NotBlank @Size(max = 128) String courseId,
        @Size(max = 255) String courseTitle,
        @NotBlank @Size(max = 128) String enrollmentId,
        @NotNull @Positive @Digits(integer = 10, fraction = 2) BigDecimal amount,
        @Pattern(regexp = "[A-Za-z]{3}") String currency,
        @NotNull PaymentMethod paymentMethod) {
}
