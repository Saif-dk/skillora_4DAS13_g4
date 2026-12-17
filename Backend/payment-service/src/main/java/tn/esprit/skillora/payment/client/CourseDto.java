package tn.esprit.skillora.payment.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CourseDto(
        Long id,
        String title,
        String status,
        BigDecimal price
) {
}
