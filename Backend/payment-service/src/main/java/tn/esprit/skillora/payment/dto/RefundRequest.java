package tn.esprit.skillora.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Digits;

import java.math.BigDecimal;

/**
 * Body of a student's refund request. When amount is absent, request the remaining refundable amount.
 */
public record RefundRequest(
        @Positive @Digits(integer = 10, fraction = 2) BigDecimal amount,
        @NotBlank @Size(max = 500) String reason) {
}
