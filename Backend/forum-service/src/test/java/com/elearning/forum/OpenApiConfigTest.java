package com.elearning.forum;

import com.elearning.forum.config.OpenApiConfig;
import io.swagger.v3.oas.models.OpenAPI;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OpenApiConfigTest {

    @Test
    void configuresGatewayServerAndBearerAuthentication() {
        OpenAPI openAPI = new OpenApiConfig().forumOpenAPI();

        assertEquals("http://localhost:8089", openAPI.getServers().get(0).getUrl());
        assertEquals(
                "bearer",
                openAPI.getComponents().getSecuritySchemes().get("bearerAuth").getScheme()
        );
        assertTrue(openAPI.getSecurity().get(0).containsKey("bearerAuth"));
    }
}
