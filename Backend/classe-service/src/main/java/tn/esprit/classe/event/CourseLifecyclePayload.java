package tn.esprit.classe.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CourseLifecyclePayload(
        Long courseId,
        String teacherId,
        String title
) {
}
