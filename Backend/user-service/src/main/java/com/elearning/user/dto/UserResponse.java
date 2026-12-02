package com.elearning.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Représentation publique d'un utilisateur (sans mot de passe)")
public class UserResponse {

    @Schema(description = "Identifiant MongoDB de l'utilisateur (24 caractères hexadécimaux)", example = "64f1a2b3c4d5e6f7a8b9c0d1")
    private String id;

    @Schema(description = "Prénom de l'utilisateur", example = "Yassine")
    private String firstName;

    @Schema(description = "Nom de famille de l'utilisateur", example = "Ben Ali")
    private String lastName;

    @Schema(description = "Adresse email de l'utilisateur", example = "etudiant1@test.com")
    private String email;

    @Schema(description = "Rôle de l'utilisateur (STUDENT, TEACHER ou ADMIN)", example = "STUDENT")
    private String role;

    @Schema(description = "Statut du compte (ACTIVE ou INACTIVE)", example = "ACTIVE")
    private String status;

    @Schema(description = "Date de création du compte (UTC)", example = "2026-11-27T11:30:00Z")
    private Instant createdAt;

    @Schema(description = "Date de dernière modification du compte (UTC)", example = "2026-12-02T10:15:00Z")
    private Instant updatedAt;
}
