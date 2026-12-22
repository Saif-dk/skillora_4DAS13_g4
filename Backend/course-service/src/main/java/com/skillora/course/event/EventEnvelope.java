package com.skillora.course.event;

import java.time.LocalDateTime;

public record EventEnvelope<T>(
        String eventId,
        String eventType,
        int eventVersion,
        LocalDateTime occurredAt,
        String producer,
        String correlationId,
        T data
) {
}
