package com.elearning.complaint.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Catégorie de réclamation")
public record CategoryResponse(
        @Schema(description = "Identifiant UUID de la catégorie", example = "11111111-2222-3333-4444-555555555555")
        String id,

        @Schema(description = "Libellé de la catégorie", example = "PAIEMENT")
        String libelle
) {
}
