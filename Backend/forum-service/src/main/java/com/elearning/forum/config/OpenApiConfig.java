package com.elearning.forum.config;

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

    @Value("${server.port:8088}")
    private String serverPort = "8088";

    @Bean
    public OpenAPI forumOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Forum Service API")
                        .version("1.0")
                        .description("""
                                Microservice de gestion du forum, catégories, publications et commentaires – plateforme Skillora.

                                Pour tester les endpoints protégés : 1) POST /api/v1/auth/login sur user-service (8086) avec un compte existant ; 2) copier la valeur du champ 'token' ; 3) cliquer sur Authorize (cadenas) ; 4) coller le token SANS 'Bearer' et SANS guillemets ; 5) cliquer Authorize puis Close. Le token expire après 24 h. Authorize se fait séparément sur chaque page Swagger.
                                """))
                .servers(List.of(
                        new Server().url("http://localhost:8089").description("Via Gateway (8089) - par défaut"),
                        new Server().url("http://localhost:" + serverPort).description("Microservice direct (" + serverPort + ")")
                ))
                .components(new Components().addSecuritySchemes(
                        "bearerAuth",
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                ))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}
