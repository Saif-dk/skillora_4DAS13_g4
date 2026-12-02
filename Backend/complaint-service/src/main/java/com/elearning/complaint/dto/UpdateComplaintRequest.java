package com.elearning.complaint.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

@Schema(description = "Données de modification d'une réclamation (uniquement si statut OPEN)")
public record UpdateComplaintRequest(

        @NotBlank(message = "Le sujet ne peut pas être vide")
        @Size(max = 150, message = "Le sujet ne doit pas dépasser 150 caractères")
        @Schema(description = "Nouveau sujet de la réclamation (150 caractères maximum)", example = "Problème de paiement mis à jour")
        String subject,

        @NotBlank(message = "La description ne peut pas être vide")
        @Schema(description = "Nouvelle description détaillée", example = "La transaction #4821 apparaît débitée sur mon compte bancaire.")
        String description,

        @NotNull(message = "La catégorie est obligatoire")
        @Schema(description = "UUID de la catégorie", example = "11111111-2222-3333-4444-555555555555")
        UUID categoryId
) {
}
