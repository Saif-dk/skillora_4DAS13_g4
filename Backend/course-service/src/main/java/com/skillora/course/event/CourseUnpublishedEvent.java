package com.skillora.course.event;

import java.time.LocalDateTime;

public record CourseUnpublishedEvent(
        String eventId,
        Long courseId,
        String reason,
        LocalDateTime occurredAt
) {
}
