package tn.esprit.gateway.filter;

import java.nio.charset.StandardCharsets;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * Blocks any external request targeting internal inter-service endpoints (/api/v1/internal/**).
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class InternalEndpointBlockingFilter implements WebFilter {

    private static final String INTERNAL_PREFIX = "/api/v1/internal/";
    private static final String INTERNAL_ROOT = "/api/v1/internal";
    private static final String NOT_FOUND_BODY =
            "{\"status\":404,\"error\":\"Not Found\",\"message\":\"Internal endpoints are not exposed via Gateway\"}";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String path = exchange.getRequest().getURI().getRawPath();
        if (path != null && (path.startsWith(INTERNAL_PREFIX) || path.equals(INTERNAL_ROOT))) {
            exchange.getResponse().setStatusCode(HttpStatus.NOT_FOUND);
            exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
            byte[] bytes = NOT_FOUND_BODY.getBytes(StandardCharsets.UTF_8);
            DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(bytes);
            return exchange.getResponse().writeWith(Mono.just(buffer));
        }
        return chain.filter(exchange);
    }
}
