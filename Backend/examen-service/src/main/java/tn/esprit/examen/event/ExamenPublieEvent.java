package tn.esprit.examen.event;

import java.time.Instant;

public record ExamenPublieEvent(
        String eventId,
        String eventType,
        int eventVersion,
        Instant occurredAt,
        String producer,
        String correlationId,
        Data data
) {
    public record Data(
            String examId,
            String courseId,
            String classId,
            String title,
            Instant startsAt,
            Instant publishedAt
    ) {
    }
}