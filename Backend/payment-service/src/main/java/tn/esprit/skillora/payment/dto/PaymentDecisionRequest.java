
package tn.esprit.skillora.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PaymentDecisionRequest(
        @NotBlank @Size(max = 500) String reason
) {
}
