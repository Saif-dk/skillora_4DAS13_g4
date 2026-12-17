package tn.esprit.examen.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CourseDto(Long id, String title, String status) {
}
