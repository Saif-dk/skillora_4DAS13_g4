package com.elearning.user.event;

import java.time.Instant;
import java.util.Map;

/**
 * Enveloppe commune des événements asynchrones Skillora (dupliquée sans librairie partagée).
 */
public record SkilloraEvent(
        String eventId,
        String eventType,
        Instant occurredAt,
        String producer,
        Map<String, Object> payload
) {
}
