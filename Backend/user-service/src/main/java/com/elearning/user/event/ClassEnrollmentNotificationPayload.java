package com.elearning.user.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ClassEnrollmentNotificationPayload(
        Long enrollmentId,
        Long classId,
        Long courseId,
        String studentId
) {
}
