package com.elearning.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(description = "Entrée du journal asynchrone de user-service (outbox ou événement reçu)")
public record EventLogItemResponse(
        @Schema(description = "Identifiant unique de l'événement (UUID)")
        String eventId,
        @Schema(description = "Type d'événement métier", example = "UserRegistered")
        String eventType,
        @Schema(description = "Direction : PUBLISHED ou RECEIVED", example = "PUBLISHED")
        String direction,
        @Schema(description = "Statut de l'événement (PENDING, PUBLISHED, FAILED, RECEIVED, IGNORED)", example = "PUBLISHED")
        String status,
        @Schema(description = "Date de création ou de traitement (ISO-8601 UTC)")
        Instant date
) {
}
