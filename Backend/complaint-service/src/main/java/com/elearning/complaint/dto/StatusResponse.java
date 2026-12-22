package com.elearning.complaint.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Statut d'une réclamation")
public record StatusResponse(
        @Schema(description = "Identifiant UUID du statut", example = "22222222-3333-4444-5555-666666666666")
        String id,

        @Schema(description = "Libellé du statut (OPEN, IN_PROGRESS, ACCEPTED, REJECTED)", example = "OPEN")
        String libelle
) {
}
