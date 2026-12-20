package com.elearning.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Identifiants client d'un microservice pour obtenir un Service Token interne")
public class ServiceTokenRequest {

    @NotBlank(message = "clientId est obligatoire")
    private String clientId;

    @NotBlank(message = "clientSecret est obligatoire")
    private String clientSecret;
}

