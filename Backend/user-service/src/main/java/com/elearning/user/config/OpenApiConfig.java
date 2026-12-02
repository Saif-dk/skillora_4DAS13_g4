package com.elearning.user.config;

import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT",
        in = SecuritySchemeIn.HEADER
)
public class OpenApiConfig {

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("User Service API")
                        .version("1.0")
                        .description("Service de gestion des utilisateurs et de l'authentification JWT " +
                                "pour la plateforme e-learning Skillora (projet ESPRIT, Architecture Web Distribuée, 4DAS13)"))
                // URL relative : les requêtes partent vers l'origine de la page (direct ou via gateway)
                .servers(List.of(new Server().url("/").description("Serveur courant")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}