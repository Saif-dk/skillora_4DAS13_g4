package com.elearning.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Données de mise à jour du profil personnel")
public class UpdateProfileRequest {

    @NotBlank(message = "Le prénom est obligatoire")
    @Schema(description = "Nouveau prénom de l'utilisateur", example = "Yassine")
    private String firstName;

    @NotBlank(message = "Le nom de famille est obligatoire")
    @Schema(description = "Nouveau nom de famille de l'utilisateur", example = "Trabelsi")
    private String lastName;
}
