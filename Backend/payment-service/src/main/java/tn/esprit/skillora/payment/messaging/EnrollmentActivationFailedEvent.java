package tn.esprit.skillora.payment.messaging;

import java.time.Instant;
import java.util.UUID;

public record EnrollmentActivationFailedEvent(
        UUID eventId,
        String eventType,
        int eventVersion,
        Instant occurredAt,
        String producer,
        String correlationId,
        Data data
) {
    public record Data(String paymentId, String enrollmentId, String reason) {
    }
}
