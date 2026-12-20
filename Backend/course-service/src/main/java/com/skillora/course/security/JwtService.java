package com.skillora.course.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwsHeader;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.LocatorAdapter;
import io.jsonwebtoken.security.SignatureException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPublicKey;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * RS256 JWT verification service using User Service JWKS endpoint.
 * Does NOT hold any private key or shared secret.
 */
@Service
public class JwtService {

    private final JwksKeyProvider keyProvider;
    private final String issuer;
    private final String userAudience;
    private final String serviceAudience;

    @Autowired
    public JwtService(
            @Value("${app.jwt.jwks-uri:http://localhost:8086/.well-known/jwks.json}") String jwksUri,
            @Value("${app.jwt.issuer:skillora-user-service}") String issuer,
            @Value("${app.jwt.audience:skillora-api}") String userAudience,
            @Value("${app.service-token.audience:skillora-course-service}") String serviceAudience) {
        this(new JwksKeyProvider(jwksUri), issuer, userAudience, serviceAudience);
    }

    JwtService(JwksKeyProvider keyProvider, String issuer, String userAudience, String serviceAudience) {
        this.keyProvider = keyProvider;
        this.issuer = issuer;
        this.userAudience = userAudience;
        this.serviceAudience = serviceAudience;
    }

    public AuthenticatedUser parseAndBuildUser(String token) {
        Claims claims = parseClaims(token);

        Set<String> audiences = claims.getAudience();
        String typ = claims.get("typ", String.class);

        if ("service".equals(typ)) {
            if (audiences == null || !audiences.contains(serviceAudience)) {
                throw new JwtException("Invalid service token audience");
            }
            String scope = claims.get("scope", String.class);
            if (scope == null || !List.of(scope.split("\\s+")).contains("internal")) {
                throw new JwtException("Service token missing internal scope");
            }
            String serviceId = claims.getSubject();
            if (serviceId == null || serviceId.isBlank()) {
                throw new JwtException("Service token missing subject");
            }
            return new AuthenticatedUser(0L, serviceId, "INTERNAL");
        }

        if (audiences == null || !audiences.contains(userAudience)) {
            throw new JwtException("Invalid token audience");
        }
        String subject = claims.getSubject();
        if (subject == null || subject.isBlank()) {
            throw new JwtException("Missing subject claim");
        }
        Long userId = resolveNumericId(subject);
        String email = claims.get("email", String.class);
        if (email == null || email.isBlank()) {
            email = subject;
        }
        String role = normalizeRole(claims.get("role", String.class));
        return new AuthenticatedUser(userId, email, role);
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

    public static Long resolveNumericId(String rawSubject) {
        try {
            return Long.parseLong(rawSubject.trim());
        } catch (NumberFormatException ignored) {
            try {
                byte[] hash = MessageDigest.getInstance("SHA-256")
                        .digest(rawSubject.trim().getBytes(StandardCharsets.UTF_8));
                long positive = ByteBuffer.wrap(hash).getLong() & Long.MAX_VALUE;
                return positive == 0L ? 1L : positive;
            } catch (NoSuchAlgorithmException ex) {
                throw new IllegalStateException("SHA-256 unavailable", ex);
            }
        }
    }

    private String normalizeRole(String role) {
        if (role == null || role.isBlank()) {
            throw new JwtException("Claim role manquant dans le token");
        }
        String normalized = role.trim().toUpperCase(Locale.ROOT);
        return normalized.startsWith("ROLE_") ? normalized.substring("ROLE_".length()) : normalized;
    }
}
