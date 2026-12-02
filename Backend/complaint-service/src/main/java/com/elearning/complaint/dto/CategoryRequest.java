package com.elearning.complaint.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Données de création ou de modification d'une catégorie de réclamation")
public record CategoryRequest(

        @NotBlank(message = "Le nom de la catégorie ne peut pas être vide")
        @Size(max = 100, message = "Le nom de la catégorie ne doit pas dépasser 100 caractères")
        @Schema(description = "Nom de la catégorie", example = "FACTURATION")
        String name
) {
}
