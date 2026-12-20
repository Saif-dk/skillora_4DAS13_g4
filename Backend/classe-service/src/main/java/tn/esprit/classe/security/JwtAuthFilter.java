package tn.esprit.classe.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwsHeader;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.LocatorAdapter;
import io.jsonwebtoken.security.SignatureException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.security.Key;
import java.security.interfaces.RSAPublicKey;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwksKeyProvider keyProvider;
    private final String issuer;
    private final String userAudience;
    private final String serviceAudience;

    public JwtAuthFilter(
            @Value("${app.jwt.jwks-uri:http://localhost:8086/.well-known/jwks.json}") String jwksUri,
            @Value("${app.jwt.issuer:skillora-user-service}") String issuer,
            @Value("${app.jwt.audience:skillora-api}") String userAudience,
            @Value("${app.service-token.audience:skillora-classroom-service}") String serviceAudience) {
        this.keyProvider = new JwksKeyProvider(jwksUri);
        this.issuer = issuer;
        this.userAudience = userAudience;
        this.serviceAudience = serviceAudience;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        if (!StringUtils.hasText(path)) {
            path = request.getRequestURI();
        }
        return path.equals("/actuator/health")
                || path.equals("/actuator/info")
                || path.startsWith("/swagger-ui")
                || path.startsWith("/v3/api-docs");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(7);
        try {
            Claims claims = parseClaims(token);

            Set<String> audiences = claims.getAudience();
            String subject = claims.getSubject();
            if (!StringUtils.hasText(subject)) {
                throw new JwtException("Missing subject claim");
            }

            if (request.getRequestURI().startsWith("/api/v1/internal/")) {
                if (audiences == null || !audiences.contains(serviceAudience)) {
                    throw new JwtException("Invalid service token audience");
                }
                String scope = claims.get("scope", String.class);
                if (scope == null || !List.of(scope.split("\\s+")).contains("internal")) {
                    throw new JwtException("Service token missing internal scope");
                }
                UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                        subject, null, List.of(new SimpleGrantedAuthority("ROLE_INTERNAL")));
                SecurityContextHolder.getContext().setAuthentication(auth);
            } else {
                if (audiences == null || !audiences.contains(userAudience)) {
                    throw new JwtException("Invalid token audience");
                }
                if ("service".equals(claims.get("typ", String.class))) {
                    throw new JwtException("Service tokens cannot be used on user endpoints");
                }
                String rawRole = claims.get("role", String.class);
                if (!StringUtils.hasText(rawRole)) {
                    throw new JwtException("Missing role claim");
                }
                String normalizedRole = rawRole.trim().toUpperCase(Locale.ROOT);
                if (normalizedRole.startsWith("ROLE_")) {
                    normalizedRole = normalizedRole.substring("ROLE_".length());
                }
                UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                        subject, null, List.of(new SimpleGrantedAuthority("ROLE_" + normalizedRole)));
                SecurityContextHolder.getContext().setAuthentication(auth);
            }
        } catch (JwksKeyProvider.JwksUnavailableException ex) {
            SecurityContextHolder.clearContext();
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"status\":503,\"message\":\"JWKS endpoint unreachable\"}");
            return;
        } catch (JwtException | IllegalArgumentException ex) {
            SecurityContextHolder.clearContext();
        }

        filterChain.doFilter(request, response);
    }

    private Claims parseClaims(String token) {
        JwtParser parser = Jwts.parser()
                .keyLocator(new LocatorAdapter<>() {
                    @Override
                    protected Key locate(JwsHeader header) {
                        if (!"RS256".equals(header.getAlgorithm())) {
                            throw new JwtException("Unsupported JWT algorithm: " + header.getAlgorithm());
                        }
                        RSAPublicKey key = keyProvider.getKey(header.getKeyId());
                        if (key == null) {
                            throw new JwtException("Unknown JWT key id: " + header.getKeyId());
                        }
                        return key;
                    }
                })
                .requireIssuer(issuer)
                .build();
        try {
            return parser.parseSignedClaims(token).getPayload();
        } catch (SignatureException ex) {
            if (keyProvider.refreshOnSignatureFailure()) {
                return parser.parseSignedClaims(token).getPayload();
            }
            throw ex;
        }
    }
}

