
package com.elearning.complaint.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    public static final String BEARER_SCHEME = "bearerAuth";

    private final String serverPort;

    public OpenApiConfig(@Value("${server.port:8087}") String serverPort) {
        this.serverPort = serverPort;
    }

    @Bean
    public OpenAPI complaintServiceOpenAPI() {
        return new OpenAPI()
                .servers(List.of(
                        new Server().url("http://localhost:8091").description("API Gateway (Docker host)"),
                        new Server().url("http://localhost:" + serverPort).description("Complaint Service (Direct dev)")
                ))
                .info(new Info()
                        .title("Complaint Service API")
                        .version("1.0")
                        .description("""
                                Microservice de gestion des réclamations – plateforme Skillora (ESPRIT, Architecture Web Distribuée, 4DAS13).

                                Ce service ne crée pas de tokens JWT. Authentifiez-vous d'abord sur user-service (POST /api/v1/auth/login), puis cliquez sur "Authorize" et collez uniquement le JWT reçu.
                                """))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME))
                .components(new Components()
                        .addSecuritySchemes(BEARER_SCHEME, new SecurityScheme()
                                .name("Authorization")
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }
}
