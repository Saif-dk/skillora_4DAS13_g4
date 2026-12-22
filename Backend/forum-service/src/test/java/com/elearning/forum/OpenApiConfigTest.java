package com.elearning.forum;

import com.elearning.forum.config.OpenApiConfig;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OpenApiConfigTest {

    @Test
    void configuresGatewayAndDirectServersAndBearerAuthentication() {
        OpenAPI openAPI = new OpenApiConfig("8088").forumOpenAPI();

        assertEquals(
                List.of("http://localhost:8089", "http://localhost:8088"),
                openAPI.getServers().stream().map(Server::getUrl).toList()
        );
        SecurityScheme scheme = openAPI.getComponents().getSecuritySchemes().get(OpenApiConfig.BEARER_SCHEME);
        assertNotNull(scheme);
        assertEquals(SecurityScheme.Type.HTTP, scheme.getType());
        assertEquals("bearer", scheme.getScheme());
        assertEquals("JWT", scheme.getBearerFormat());
        assertEquals("Authorization", scheme.getName());
        assertTrue(openAPI.getSecurity().get(0).containsKey(OpenApiConfig.BEARER_SCHEME));
    }
}
