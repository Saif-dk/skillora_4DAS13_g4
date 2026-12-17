package com.elearning.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Profil public minimal d'un utilisateur pour l'enrichissement inter-services (sans email ni statut)")
public record PublicUserDto(
        @Schema(description = "Identifiant MongoDB de l'utilisateur", example = "64f1a2b3c4d5e6f7a8b9c0d1")
        String id,

        @Schema(description = "Nom d'affichage public (Prénom N.)", example = "Yassine B.")
        String displayName,

        @Schema(description = "Rôle (STUDENT, TEACHER, ADMIN)", example = "STUDENT")
        String role
) {
}
