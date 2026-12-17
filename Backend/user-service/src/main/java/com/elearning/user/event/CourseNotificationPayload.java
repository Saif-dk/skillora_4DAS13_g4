package com.elearning.user.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CourseNotificationPayload(
        Long courseId,
        String teacherId,
        String title
) {
}
