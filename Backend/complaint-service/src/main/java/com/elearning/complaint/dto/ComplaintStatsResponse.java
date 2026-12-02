package com.elearning.complaint.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;

@Schema(description = "Statistiques globales des réclamations")
public record ComplaintStatsResponse(
        @Schema(description = "Nombre total de réclamations", example = "12")
        long total,

        @Schema(description = "Répartition du nombre de réclamations par statut", example = "{\"OPEN\": 4, \"IN_PROGRESS\": 3, \"ACCEPTED\": 4, \"REJECTED\": 1}")
        Map<String, Long> byStatus,

        @Schema(description = "Répartition du nombre de réclamations par catégorie", example = "{\"PAIEMENT\": 5, \"COURS\": 4, \"EXAMEN\": 2, \"TECHNIQUE\": 1, \"AUTRE\": 0}")
        Map<String, Long> byCategory
) {
}
