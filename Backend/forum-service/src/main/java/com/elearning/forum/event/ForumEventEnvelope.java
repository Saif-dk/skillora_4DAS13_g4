package com.elearning.forum.event;

import java.time.Instant;

public record ForumEventEnvelope<T>(
        String eventId,
        String eventType,
        int eventVersion,
        Instant occurredAt,
        String producer,
        String correlationId,
        T data
) {
}
