package tn.esprit.skillora.payment.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record UserSummaryDto(
        String id,
        String fullName,
        String email,
        String role,
        String status
) {
}
