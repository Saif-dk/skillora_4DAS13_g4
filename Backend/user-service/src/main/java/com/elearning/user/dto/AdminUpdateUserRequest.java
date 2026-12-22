package com.elearning.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Données de modification d'un utilisateur par un administrateur")
public class AdminUpdateUserRequest {

    @NotBlank(message = "Le prénom est obligatoire")
    @Schema(description = "Prénom de l'utilisateur", example = "Yassine")
    private String firstName;

    @NotBlank(message = "Le nom de famille est obligatoire")
    @Schema(description = "Nom de famille de l'utilisateur", example = "Ben Ali")
    private String lastName;

    @NotBlank(message = "Le rôle est obligatoire")
    @Schema(description = "Rôle attribué : STUDENT ou TEACHER", example = "TEACHER")
    private String role;
}
