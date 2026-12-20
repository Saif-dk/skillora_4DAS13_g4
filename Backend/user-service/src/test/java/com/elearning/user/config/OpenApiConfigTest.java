package com.elearning.user.config;

import com.elearning.user.controller.AuthController;
import com.elearning.user.dto.LoginRequest;
import com.elearning.user.dto.RegisterRequest;
import com.elearning.user.dto.ServiceTokenRequest;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.servers.Server;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class OpenApiConfigTest {

    @Test
    void openApiConfiguresGatewayAndDirectServersAndBearerScheme() {
        OpenApiConfig config = new OpenApiConfig("8086");
        OpenAPI openAPI = config.openAPI();

        List<String> urls = openAPI.getServers().stream().map(Server::getUrl).toList();
        assertThat(urls).containsExactly("http://localhost:8089", "http://localhost:8086");
        assertThat(openAPI.getSecurity()).isNotEmpty();
        assertThat(openAPI.getSecurity().get(0)).containsKey("bearerAuth");

        SecurityScheme scheme = OpenApiConfig.class.getAnnotation(SecurityScheme.class);
        assertThat(scheme).isNotNull();
        assertThat(scheme.name()).isEqualTo("bearerAuth");
        assertThat(scheme.type()).isEqualTo(SecuritySchemeType.HTTP);
        assertThat(scheme.scheme()).isEqualTo("bearer");
        assertThat(scheme.bearerFormat()).isEqualTo("JWT");
    }

    @Test
    void publicAuthEndpointsHaveEmptySecurityRequirements() throws Exception {
        for (Method method : List.of(
                AuthController.class.getMethod("register", RegisterRequest.class),
                AuthController.class.getMethod("login", LoginRequest.class),
                AuthController.class.getMethod("issueServiceToken", ServiceTokenRequest.class)
        )) {
            SecurityRequirements annotation = method.getAnnotation(SecurityRequirements.class);
            assertThat(annotation)
                    .as("%s must be marked @SecurityRequirements (empty)", method.getName())
                    .isNotNull();
            assertThat(annotation.value()).isEmpty();
        }
    }

    @Test
    void rabbitMqConfigDeclaresDurableExchangesQueuesAndDlqs() {
        RabbitMQConfig config = new RabbitMQConfig();
        TopicExchange events = config.skilloraEventsExchange();
        TopicExchange dlx = config.skilloraDlxExchange();

        assertThat(events.getName()).isEqualTo("skillora.events");
        assertThat(events.isDurable()).isTrue();
        assertThat(dlx.getName()).isEqualTo("skillora.dlx");
        assertThat(dlx.isDurable()).isTrue();

        Queue complaintQueue = config.complaintEventsQueue();
        assertThat(complaintQueue.getName()).isEqualTo("user-service.complaint-events");
        assertThat(complaintQueue.isDurable()).isTrue();
        assertThat(complaintQueue.getArguments())
                .containsEntry("x-dead-letter-exchange", "skillora.dlx")
                .containsEntry("x-dead-letter-routing-key", "user-service.complaint-events.dlq");

        Queue notificationsQueue = config.notificationsQueue();
        assertThat(notificationsQueue.getName()).isEqualTo("user-service.notifications");
        assertThat(notificationsQueue.isDurable()).isTrue();
        assertThat(notificationsQueue.getArguments())
                .containsEntry("x-dead-letter-exchange", "skillora.dlx")
                .containsEntry("x-dead-letter-routing-key", "user-service.notifications.dlq");

        assertThat(config.complaintEventsDlq().getName()).isEqualTo("user-service.complaint-events.dlq");
        assertThat(config.notificationsDlq().getName()).isEqualTo("user-service.notifications.dlq");
    }
}
