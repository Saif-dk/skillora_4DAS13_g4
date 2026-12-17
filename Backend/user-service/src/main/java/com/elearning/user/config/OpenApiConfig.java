package com.elearning.user.config;

import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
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

    @Value("${server.port:8086}")
    private String serverPort = "8086";

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .servers(List.of(
                        new Server().url("http://localhost:8089").description("Via Gateway (8089) - par défaut"),
                        new Server().url("http://localhost:" + serverPort).description("Microservice direct (" + serverPort + ")")
                ))
                .info(new Info()
                        .title("User Service API")
                        .version("1.0")
                        .description("Service de gestion des utilisateurs et de l'authentification JWT " +
                                "pour la plateforme e-learning Skillora (projet ESPRIT, Architecture Web Distribuée, 4DAS13)"))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}
