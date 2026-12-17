package com.elearning.complaint.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Statut d'intégration synchrone et asynchrone de complaint-service")
public record IntegrationStatusResponse(
        @Schema(description = "Disponibilité synchrone de user-service via Feign", example = "UP")
        String userService,

        @Schema(description = "Disponibilité du broker RabbitMQ", example = "UP")
        String rabbitmq,

        @Schema(description = "Nombre d'instances USER-SERVICE enregistrées dans Eureka", example = "1")
        int eurekaInstancesUserService
) {
}
