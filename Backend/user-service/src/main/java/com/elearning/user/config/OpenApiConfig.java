
package com.elearning.user.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.OAuthFlow;
import io.swagger.v3.oas.models.security.OAuthFlows;
import io.swagger.v3.oas.models.security.Scopes;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    private final String serverPort;
    private final String keycloakIssuer;

    public OpenApiConfig(
            @Value("${server.port:8086}") String serverPort,
            @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}") String keycloakIssuer
    ) {
        this.serverPort = serverPort;
        this.keycloakIssuer = keycloakIssuer;
    }

    @Bean
    public OpenAPI openAPI() {
        String authorizationUrl =
                keycloakIssuer + "/protocol/openid-connect/auth";

        String tokenUrl =
                keycloakIssuer + "/protocol/openid-connect/token";

        return new OpenAPI()
                .servers(List.of(
                        new Server()
                                .url("http://localhost:8091")
                                .description("API Gateway (Docker host)"),
                        new Server()
                                .url("http://localhost:" + serverPort)
                                .description("User Service (Direct dev)")
                ))
                .info(new Info()
                        .title("User Service API")
                        .version("1.0")
                        .description("Skillora User Service API"))
                .components(new Components()
                        .addSecuritySchemes("keycloakBearer",
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.OAUTH2)
                                        .flows(new OAuthFlows()
                                                .authorizationCode(
                                                        new OAuthFlow()
                                                                .authorizationUrl(authorizationUrl)
                                                                .tokenUrl(tokenUrl)
                                                                .scopes(new Scopes()
                                                                        .addString("openid", "OpenID Connect")
                                                                        .addString("profile", "User profile")
                                                                        .addString("email", "User email")
                                                                )
                                                )
                                        )
                        )
                        .addSecuritySchemes("skilloraBearer",
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")
                                        .description("Skillora application JWT"))
                )
                .addSecurityItem(
                        new SecurityRequirement()
                                .addList("skilloraBearer")
                );
    }
}
