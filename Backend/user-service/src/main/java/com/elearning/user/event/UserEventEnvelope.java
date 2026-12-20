package com.elearning.user.event;

import java.time.Instant;

public record UserEventEnvelope<T>(
        String eventId,
        String eventType,
        int eventVersion,
        Instant occurredAt,
        String producer,
        String correlationId,
        T data
) {
}

