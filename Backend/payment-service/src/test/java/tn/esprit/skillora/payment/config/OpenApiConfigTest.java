package tn.esprit.skillora.payment.config;

import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.junit.jupiter.api.Test;
import tn.esprit.skillora.payment.web.WebhookController;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class OpenApiConfigTest {

    @Test
    void configuresGatewayAndDirectServersAndBearerAuth() {
        OpenAPI openAPI = new OpenApiConfig("8084").paymentServiceOpenAPI();

        assertThat(openAPI.getServers()).extracting(Server::getUrl)
                .containsExactly("http://localhost:8089", "http://localhost:8084");
        SecurityScheme scheme = openAPI.getComponents().getSecuritySchemes().get(OpenApiConfig.BEARER_SCHEME);
        assertThat(scheme).isNotNull();
        assertThat(scheme.getType()).isEqualTo(SecurityScheme.Type.HTTP);
        assertThat(scheme.getScheme()).isEqualTo("bearer");
        assertThat(scheme.getBearerFormat()).isEqualTo("JWT");
        assertThat(scheme.getName()).isEqualTo("Authorization");
        assertThat(openAPI.getSecurity().get(0)).containsKey(OpenApiConfig.BEARER_SCHEME);
    }

    @Test
    void webhookEndpointHasEmptySecurityRequirements() {
        Method receive = Arrays.stream(WebhookController.class.getDeclaredMethods())
                .filter(m -> m.getName().equals("receive"))
                .findFirst()
                .orElseThrow();
        SecurityRequirements reqs = receive.getAnnotation(SecurityRequirements.class);
        assertThat(reqs).isNotNull();
        assertThat(reqs.value()).isEmpty();
    }
}
