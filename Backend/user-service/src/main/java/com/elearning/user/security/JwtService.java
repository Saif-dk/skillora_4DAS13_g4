package com.elearning.user.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class JwtService {

    private final RsaKeyProvider keyProvider;
    private final long expirationMs;
    private final String issuer;
    private final String audience;

    public JwtService(
            RsaKeyProvider keyProvider,
            @Value("${app.jwt.expiration-ms:86400000}") long expirationMs,
            @Value("${app.jwt.issuer:skillora-user-service}") String issuer,
            @Value("${app.jwt.audience:skillora-api}") String audience) {
        this.keyProvider = keyProvider;
        this.expirationMs = expirationMs;
        this.issuer = issuer;
        this.audience = audience;
    }

    public String generateToken(
            String userId,
            String email,
            String role,
            String name
    ) {
        Instant now = Instant.now();

        return Jwts.builder()
                .header()
                .keyId(keyProvider.getKeyId())
                .type("JWT")
                .and()
                .issuer(issuer)
                .subject(userId)
                .audience().add(audience).and()
                .id(UUID.randomUUID().toString())
                .claim("email", email)
                .claim("role", role)
                .claim("name", name)
                .claim("typ", "user")
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusMillis(expirationMs)))
                .signWith(keyProvider.getPrivateKey(), Jwts.SIG.RS256)
                .compact();
    }
    public String generateServiceToken(String clientId, List<String> audiences, String scope, long ttlSeconds) {
        Instant now = Instant.now();
        var builder = Jwts.builder()
                .header()
                .keyId(keyProvider.getKeyId())
                .type("JWT")
                .and()
                .issuer(issuer)
                .subject(clientId)
                .id(UUID.randomUUID().toString())
                .claim("scope", scope)
                .claim("typ", "service")
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(ttlSeconds)));
        for (String aud : audiences) {
            builder.audience().add(aud).and();
        }
        return builder.signWith(keyProvider.getPrivateKey(), Jwts.SIG.RS256).compact();
    }

    public Claims parse(String token) {
        return Jwts.parser()
                .verifyWith(keyProvider.getPublicKey())
                .requireIssuer(issuer)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public Claims parseUserToken(String token) {
        Claims claims = parse(token);
        Set<String> tokenAudiences = claims.getAudience();
        if (tokenAudiences == null || !tokenAudiences.contains(audience)) {
            throw new JwtException("Invalid token audience");
        }
        if ("service".equals(claims.get("typ", String.class))) {
            throw new JwtException("Service tokens cannot be used on user endpoints");
        }
        return claims;
    }

    public String getIssuer() {
        return issuer;
    }

    public String getAudience() {
        return audience;
    }
}
