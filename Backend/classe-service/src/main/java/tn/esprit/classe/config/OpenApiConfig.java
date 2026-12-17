package tn.esprit.classe.config;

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

    @Value("${server.port:8083}")
    private String serverPort = "8083";

    @Bean
    public OpenAPI classeServiceOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Classe Service API")
                        .version("1.0")
                        .description("""
                                Microservice de gestion des classes, séances et inscriptions – plateforme Skillora.

                                Pour tester les endpoints protégés : 1) POST /api/v1/auth/login sur user-service (8086) avec un compte existant ; 2) copier la valeur du champ 'token' ; 3) cliquer sur Authorize (cadenas) ; 4) coller le token SANS 'Bearer' et SANS guillemets ; 5) cliquer Authorize puis Close. Le token expire après 24 h. Authorize se fait séparément sur chaque page Swagger.
                                """))
                .servers(List.of(
                        new Server().url("http://localhost:8089").description("Via Gateway (8089) - par défaut"),
                        new Server().url("http://localhost:" + serverPort).description("Microservice direct (" + serverPort + ")")
                ))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}
