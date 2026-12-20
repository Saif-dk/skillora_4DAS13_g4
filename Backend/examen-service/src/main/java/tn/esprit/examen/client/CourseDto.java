package tn.esprit.examen.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

/**
 * DTO distant : reprend les clés du JSON renvoyé par GET /api/v1/courses/{id}.
 * Les champs non listés (lessons, resources, dates...) sont ignorés.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CourseDto(
        Long id,
        String title,
        String description,
        String category,
        String level,
        String status,      // DRAFT, PUBLISHED, ARCHIVED
        BigDecimal price,
        Long teacherId
) {
}