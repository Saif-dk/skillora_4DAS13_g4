package com.elearning.complaint.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(description = "Réponse associée à une réclamation")
public record ReplyResponse(
        @Schema(description = "Identifiant UUID de la réponse", example = "f9e8d7c6-b5a4-3210-9876-543210fedcba")
        String id,

        @Schema(description = "Identifiant MongoDB de l'expéditeur (24 caractères hexadécimaux)", example = "64f1a2b3c4d5e6f7a8b9c0d1")
        String senderId,

        @Schema(description = "Rôle de l'expéditeur (STUDENT, TEACHER ou ADMIN)", example = "STUDENT")
        String senderRole,

        @Schema(description = "Contenu de la réponse", example = "Merci de me répondre rapidement.")
        String content,

        @Schema(description = "Date de création de la réponse (UTC)", example = "2026-11-27T13:12:00Z")
        Instant createdAt
) {
}
