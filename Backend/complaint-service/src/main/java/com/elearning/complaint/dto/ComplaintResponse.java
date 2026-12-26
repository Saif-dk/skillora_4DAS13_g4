
package com.elearning.complaint.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;

@Schema(description = "Détails complets d'une réclamation avec ses réponses")
public record ComplaintResponse(

        @Schema(
                description = "Identifiant UUID de la réclamation",
                example = "a1b2c3d4-e5f6-7890-abcd-ef1234567890"
        )
        String id,

        @Schema(
                description = "Référence unique générée automatiquement",
                example = "REC-8F3K2P9Q"
        )
        String reference,

        @Schema(
                description = "Identifiant MongoDB du demandeur",
                example = "64f1a2b3c4d5e6f7a8b9c0d1"
        )
        String requesterId,

        @Schema(description = "Identifiant du cours concerné (null si aucun cours)")
        Long courseId,

        @Schema(description = "Identifiant du paiement concerné (null si aucun paiement)")
        Long paymentId,

        @Schema(description = "Sujet de la réclamation", example = "Problème de paiement")
        String subject,

        @Schema(
                description = "Description complète de la réclamation",
                example = "J'ai payé mais je n'ai pas accès au cours."
        )
        String description,

        @Schema(description = "Libellé de la catégorie", example = "PAIEMENT")
        String category,

        @Schema(description = "Statut actuel (OPEN, IN_PROGRESS, ACCEPTED, REJECTED)", example = "OPEN")
        String status,

        @Schema(description = "Identifiant MongoDB de l'administrateur assigné (null si non assigné)")
        String assignedAdminId,

        @Schema(description = "Date de création (UTC)", example = "2026-11-27T13:10:00Z")
        Instant createdAt,

        @Schema(description = "Date de dernière modification (UTC)", example = "2026-11-27T13:15:00Z")
        Instant updatedAt,

        @Schema(description = "Liste des réponses triées par date croissante")
        List<ReplyResponse> replies
) {
}
