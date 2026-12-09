package tn.esprit.examen.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI examenServiceOpenAPI() {
        return new OpenAPI()
                .info(new Info().title("Examen Service API").version("1.0"))
                .servers(List.of(new Server().url("http://localhost:8089").description("API Gateway")));
    }
}
