package tn.esprit.skillora.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RefundDecisionRequest(
        @NotBlank @Size(max = 500) String reason) {
}
