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
@Schema(description = "Réponse d'émission d'un Service Token RS256 interne")
public class ServiceTokenResponse {

    private String accessToken;
    private long expiresIn;
    private String tokenType;
}

