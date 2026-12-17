package com.skillora.course.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ClassEnrollmentPayload(
        Long enrollmentId,
        Long classId,
        Long courseId,
        String studentId
) {
}
