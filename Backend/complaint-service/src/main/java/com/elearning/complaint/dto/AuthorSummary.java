package com.elearning.complaint.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Informations publiques de l'auteur récupérées depuis user-service")
public record AuthorSummary(
        @Schema(description = "Identifiant de l'auteur", example = "64f1a2b3c4d5e6f7a8b9c0d1")
        String id,

        @Schema(description = "Nom complet de l'auteur", example = "Yassine Ben Ali")
        String fullName,

        @Schema(description = "Email de l'auteur", example = "etudiant1@test.com")
        String email
) {
}
