package com.elearning.complaint.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Requête de mise à jour du statut d'une réclamation")
public record UpdateStatusRequest(

        @NotBlank(message = "Le statut ne peut pas être vide")
        @Schema(description = "Nouveau statut autorisé : IN_PROGRESS, ACCEPTED ou REJECTED", example = "ACCEPTED")
        String status
) {
}
