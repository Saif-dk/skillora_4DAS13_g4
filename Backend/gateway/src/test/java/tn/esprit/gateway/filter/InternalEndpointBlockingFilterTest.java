package tn.esprit.gateway.filter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

class InternalEndpointBlockingFilterTest {

    private final InternalEndpointBlockingFilter filter = new InternalEndpointBlockingFilter();

    @Test
    void forwardsInternalPathsByDefaultForSwaggerTesting() {
        assertForwarded("/api/v1/internal/courses/1");
        assertForwarded("/api/v1/internal/enrollments/active?courseId=1&studentId=u1");
        assertForwarded("/api/v1/courses/1");
    }

    @Test
    void blocksInternalPathsOnlyWhenExplicitlyEnabled() {
        InternalEndpointBlockingFilter strictFilter = new InternalEndpointBlockingFilter(true);
        AtomicBoolean invoked = new AtomicBoolean(false);
        MockServerWebExchange exchange =
                MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/internal/courses/1").build());
        WebFilterChain chain = ex -> {
            invoked.set(true);
            return Mono.empty();
        };

        strictFilter.filter(exchange, chain).block();

        assertFalse(invoked.get());
        assertEquals(HttpStatus.NOT_FOUND, exchange.getResponse().getStatusCode());
    }

    private void assertForwarded(String uri) {
        AtomicBoolean invoked = new AtomicBoolean(false);
        MockServerWebExchange exchange =
                MockServerWebExchange.from(MockServerHttpRequest.get(uri).build());
        WebFilterChain chain = ex -> {
            invoked.set(true);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertTrue(invoked.get());
    }
}
