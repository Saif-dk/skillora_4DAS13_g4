package tn.esprit.skillora.payment.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
        info = @Info(title = "Skillora - Payment Service", version = "v1",
                description = "Payments, invoices and refunds of the e-learning platform"),
        servers = @Server(url = "/"))
public class OpenApiConfig {
}
