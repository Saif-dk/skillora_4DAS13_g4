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

    private final String serverPort;

    public OpenApiConfig(@Value("${server.port:8086}") String serverPort) {
        this.serverPort = serverPort;
    }

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .servers(List.of(
                        new Server().url("http://localhost:8089").description("API Gateway"),
                        new Server().url("http://localhost:" + serverPort).description("User Service (Direct dev)")
                ))
                .info(new Info()
                        .title("User Service API")
                        .version("1.0")
                        .description("Service de gestion des utilisateurs et de l'authentification JWT " +
                                "pour la plateforme e-learning Skillora (projet ESPRIT, Architecture Web Distribuée, 4DAS13)"))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}
