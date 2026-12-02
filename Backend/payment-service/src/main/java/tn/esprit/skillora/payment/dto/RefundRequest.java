package tn.esprit.skillora.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * {@code amount} is optional: when absent, the whole remaining amount is refunded.
 * {@code requestedBy} is optional (who asked for the refund, e.g. the admin's name); default "admin".
 */
public record RefundRequest(
        @Positive BigDecimal amount,
        @NotBlank @Size(max = 500) String reason,
        @Size(max = 64) String requestedBy) {
}
