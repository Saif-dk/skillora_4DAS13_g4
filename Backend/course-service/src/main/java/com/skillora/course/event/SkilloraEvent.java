package com.skillora.course.event;

import java.time.Instant;
import java.util.Map;

public record SkilloraEvent(
        String eventId,
        String eventType,
        Instant occurredAt,
        String producer,
        Map<String, Object> payload
) {
}
