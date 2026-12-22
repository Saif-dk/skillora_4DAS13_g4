package com.elearning.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Réponse d'authentification contenant le token JWT et les informations utilisateur")
public class AuthResponse {

    @Schema(description = "Token JWT signé en HS256", example = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiI2NGYxYTJiM2M0ZDVlNmY3YThiOWMwZDEifQ.signature")
    private String token;

    @Schema(description = "Type de token HTTP", example = "Bearer")
    private String tokenType;

    @Schema(description = "Informations du compte authentifié")
    private UserResponse user;
}
