package tn.esprit.skillora.payment.messaging;

import java.time.Instant;
import java.util.UUID;

public record PaymentEventEnvelope<T>(
        UUID eventId,
        String eventType,
        int eventVersion,
        Instant occurredAt,
        String producer,
        String correlationId,
        T data
) {
}
