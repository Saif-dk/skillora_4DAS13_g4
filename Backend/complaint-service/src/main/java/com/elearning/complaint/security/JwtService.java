package com.elearning.complaint.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwsHeader;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.LocatorAdapter;
import io.jsonwebtoken.security.SignatureException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.security.Key;
import java.security.interfaces.RSAPublicKey;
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
    private final String audience;

    public JwtService(
            @Value("${app.jwt.jwks-uri:http://localhost:8086/.well-known/jwks.json}") String jwksUri,
            @Value("${app.jwt.issuer:skillora-user-service}") String issuer,
            @Value("${app.jwt.audience:skillora-api}") String audience) {
        this.keyProvider = new JwksKeyProvider(jwksUri);
        this.issuer = issuer;
        this.audience = audience;
    }

    public Claims parseToken(String token) {
        Claims claims = parseClaims(token);

        Set<String> audiences = claims.getAudience();
        if (audiences == null || !audiences.contains(audience)) {
            throw new JwtException("Invalid token audience");
        }
        if ("service".equals(claims.get("typ", String.class))) {
            throw new JwtException("Service tokens cannot be used on user endpoints");
        }
        return claims;
    }

    public AuthUser extractAuthUser(String token) {
        Claims claims = parseToken(token);
        String userId = claims.getSubject();
        if (userId == null || userId.isBlank()) {
            throw new JwtException("Missing subject claim");
        }
        String role = claims.get("role", String.class);
        if (role == null || role.isBlank()) {
            throw new JwtException("Missing role claim");
        }
        String normalizedRole = role.trim().toUpperCase(Locale.ROOT);
        if (normalizedRole.startsWith("ROLE_")) {
            normalizedRole = normalizedRole.substring("ROLE_".length());
        }
        return new AuthUser(userId, claims.get("email", String.class), normalizedRole);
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
