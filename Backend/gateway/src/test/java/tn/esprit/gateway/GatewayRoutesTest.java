package tn.esprit.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "spring.cloud.discovery.enabled=false"
})
class GatewayRoutesTest {

    @Autowired
    private RouteLocator routeLocator;

    @Test
    void registersAll14ServiceAndDocsRoutesWithExpectedUrisAndPathPredicates() {
        List<Route> routes = routeLocator.getRoutes().collectList().block();
        assertNotNull(routes);
        assertEquals(14, routes.size());

        Map<String, Route> byId = routes.stream()
                .collect(Collectors.toMap(Route::getId, r -> r));

        assertMatches(byId.get("user-api"), "lb://USER-SERVICE", "/api/v1/auth/login");
        assertMatches(byId.get("user-api"), "lb://USER-SERVICE", "/api/v1/users/me");
        assertMatches(byId.get("user-api"), "lb://USER-SERVICE", "/api/v1/admin/users/events");

        assertMatches(byId.get("complaint-api"), "lb://COMPLAINT-SERVICE", "/api/v1/complaints/1");
        assertMatches(byId.get("complaint-api"), "lb://COMPLAINT-SERVICE", "/api/v1/admin/complaints/stats");
        assertMatches(byId.get("complaint-api"), "lb://COMPLAINT-SERVICE", "/api/v1/complaint-categories");
        assertMatches(byId.get("complaint-api"), "lb://COMPLAINT-SERVICE", "/api/v1/complaint-statuses");
        assertMatches(byId.get("complaint-api"), "lb://COMPLAINT-SERVICE", "/api/v1/admin/integration/status");

        assertMatches(byId.get("course-api"), "lb://skillora-course-service", "/api/v1/courses/1");
        assertMatches(byId.get("course-api"), "lb://skillora-course-service", "/api/v1/lessons/1/reorder");
        assertMatches(byId.get("course-api"), "lb://skillora-course-service", "/api/v1/resources/1");
        assertMatches(byId.get("course-api"), "lb://skillora-course-service", "/api/v1/admin/courses/events");
        assertMatches(byId.get("course-api"), "lb://skillora-course-service", "/uploads/file.pdf");

        assertMatches(byId.get("classe-api"), "lb://classe-service", "/api/v1/classes/1");
        assertMatches(byId.get("classe-api"), "lb://classe-service", "/api/v1/enrollments");
        assertMatches(byId.get("classe-api"), "lb://classe-service", "/api/v1/sessions/1/status");
        assertMatches(byId.get("classe-api"), "lb://classe-service", "/api/v1/admin/classes/events");

        assertMatches(byId.get("payment-api"), "lb://payment-service", "/api/payments/1");
        assertMatches(byId.get("payment-api"), "lb://payment-service", "/api/dev/payments/REF/simulate");
        assertMatches(byId.get("payment-api"), "lb://payment-service", "/api/invoices/1/download");
        assertMatches(byId.get("payment-api"), "lb://payment-service", "/api/v1/admin/payments/events");

        assertMatches(byId.get("examen-api"), "lb://examen-service", "/api/examens/1/publier");
        assertMatches(byId.get("examen-api"), "lb://examen-service", "/api/questions/1");
        assertMatches(byId.get("examen-api"), "lb://examen-service", "/api/v1/admin/examens/events");

        assertMatches(byId.get("forum-api"), "lb://FORUM-SERVICE", "/api/v1/forum/posts/1");
        assertMatches(byId.get("forum-api"), "lb://FORUM-SERVICE", "/api/v1/admin/forum/posts/1/pin");

        assertMatches(byId.get("user-docs"), "lb://USER-SERVICE", "/docs/user/v3/api-docs");
        assertMatches(byId.get("complaint-docs"), "lb://COMPLAINT-SERVICE", "/docs/complaint/v3/api-docs");
        assertMatches(byId.get("course-docs"), "lb://skillora-course-service", "/docs/course/v3/api-docs");
        assertMatches(byId.get("classe-docs"), "lb://classe-service", "/docs/classe/v3/api-docs");
        assertMatches(byId.get("payment-docs"), "lb://payment-service", "/docs/payment/v3/api-docs");
        assertMatches(byId.get("examen-docs"), "lb://examen-service", "/docs/examen/v3/api-docs");
        assertMatches(byId.get("course-api"), "lb://skillora-course-service", "/api/v1/internal/courses/1");
        assertMatches(byId.get("classe-api"), "lb://classe-service", "/api/v1/internal/enrollments/active");
        assertMatches(byId.get("forum-docs"), "lb://FORUM-SERVICE", "/docs/forum/v3/api-docs");
    }

    private void assertMatches(Route route, String expectedUri, String path) {
        assertNotNull(route);
        assertEquals(expectedUri, route.getUri().toString());
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get(path).build());
        Boolean matched = Mono.from(route.getPredicate().apply(exchange)).block();
        assertTrue(Boolean.TRUE.equals(matched), "Expected route " + route.getId() + " to match " + path);
    }
}
