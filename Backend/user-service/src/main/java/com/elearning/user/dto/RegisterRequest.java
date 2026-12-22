package com.elearning.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Données d'inscription d'un nouvel utilisateur")
public class RegisterRequest {

    @NotBlank(message = "Le prénom est obligatoire")
    @Schema(description = "Prénom de l'utilisateur", example = "Yassine")
    private String firstName;

    @NotBlank(message = "Le nom de famille est obligatoire")
    @Schema(description = "Nom de famille de l'utilisateur", example = "Ben Ali")
    private String lastName;

    @NotBlank(message = "L'email est obligatoire")
    @Email(message = "Format d'email invalide")
    @Schema(description = "Adresse email unique", example = "etudiant1@test.com")
    private String email;

    @NotBlank(message = "Le mot de passe est obligatoire")
    @Size(min = 8, message = "Le mot de passe doit contenir au moins 8 caractères")
    @Schema(description = "Mot de passe (minimum 8 caractères)", example = "Test1234!")
    private String password;

    @Schema(description = "Rôle souhaité : STUDENT (par défaut) ou TEACHER", example = "STUDENT")
    private String role;
}
