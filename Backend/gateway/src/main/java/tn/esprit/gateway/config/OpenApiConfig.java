
package tn.esprit.gateway.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.GlobalOperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI gatewayOpenAPI() {
        return new OpenAPI()
                .components(new Components()
                        .addSecuritySchemes("KeycloakBearer",
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT"))
                        .addSecuritySchemes("SkilloraBearer",
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")));
    }

    @Bean
    public GlobalOperationCustomizer operationCustomizer() {
        return (operation, handlerMethod) -> {
            String methodName = handlerMethod.getMethod().getName();

            if ("exchangeToken".equals(methodName)) {
                operation.addSecurityItem(
                        new SecurityRequirement().addList("KeycloakBearer"));
            } else if (requiresAuthentication(handlerMethod)) {
                operation.addSecurityItem(
                        new SecurityRequirement().addList("SkilloraBearer"));
            }

            return operation;
        };
    }

    private boolean requiresAuthentication(
            org.springframework.web.method.HandlerMethod handlerMethod) {
        return true;
    }
}
