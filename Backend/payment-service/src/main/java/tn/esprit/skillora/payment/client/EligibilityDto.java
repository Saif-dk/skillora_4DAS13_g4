package tn.esprit.skillora.payment.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record EligibilityDto(
        boolean eligible,
        String enrollmentStatus
) {
}
