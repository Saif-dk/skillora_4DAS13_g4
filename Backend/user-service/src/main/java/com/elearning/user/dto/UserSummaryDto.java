package com.elearning.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Résumé public d'un utilisateur pour les appels inter-services (sans mot de passe)")
public record UserSummaryDto(
        @Schema(description = "Identifiant MongoDB de l'utilisateur", example = "64f1a2b3c4d5e6f7a8b9c0d1")
        String id,

        @Schema(description = "Nom complet de l'utilisateur", example = "Yassine Ben Ali")
        String fullName,

        @Schema(description = "Adresse email", example = "etudiant1@test.com")
        String email,

        @Schema(description = "Rôle (STUDENT, TEACHER, ADMIN)", example = "STUDENT")
        String role,

        @Schema(description = "Statut du compte (ACTIVE, INACTIVE)", example = "ACTIVE")
        String status
) {
}
