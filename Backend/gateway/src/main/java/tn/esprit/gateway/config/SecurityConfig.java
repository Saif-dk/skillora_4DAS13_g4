package tn.esprit.gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.oauth2.server.resource.web.server.authentication.ServerBearerTokenAuthenticationConverter;
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(
            ServerHttpSecurity http) {

        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .authorizeExchange(exchanges -> exchanges
                        .pathMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .pathMatchers(
                                "/swagger-ui/**",
                                "/swagger-ui.html",
                                "/v3/api-docs/**",
                                "/webjars/**",
                                "/actuator/health",
                                "/docs/**",
                                "/api/course/v3/api-docs",
                                "/api/classe/v3/api-docs",
                                "/api/examens/v3/api-docs",
                                "/api/payments/v3/api-docs",
                                "/api/enrollments/v3/api-docs",
                                "/api/sessions/v3/api-docs"
                        ).permitAll()
                        .pathMatchers(
                                HttpMethod.POST,
                                "/api/v1/auth/register",
                                "/api/v1/auth/exchange"
                        ).permitAll()
                        .anyExchange().authenticated()
                )
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> {})
                        .bearerTokenConverter(exchange -> {
                            if ("/api/v1/auth/exchange".equals(
                                    exchange.getRequest().getPath().value())) {
                                return reactor.core.publisher.Mono.empty();
                            }

                            return new ServerBearerTokenAuthenticationConverter()
                                    .convert(exchange);
                        })
                )
                .build();
    }
}