package com.skillora.course.api;

import com.sun.net.httpserver.HttpServer;
import io.jsonwebtoken.Jwts;
import org.springframework.test.context.DynamicPropertyRegistry;

import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;

final class TestJwtSupport {

    static final String KID = "test-kid";
    static final KeyPair KEY_PAIR = generateKeyPair();
    private static HttpServer server;

    private TestJwtSupport() {
    }

    static synchronized void register(DynamicPropertyRegistry registry) {
        if (server == null) {
            try {
                RSAPublicKey pub = (RSAPublicKey) KEY_PAIR.getPublic();
                String json = "{\"keys\":[{\"kty\":\"RSA\",\"use\":\"sig\",\"alg\":\"RS256\",\"kid\":\"" + KID
                        + "\",\"n\":\"" + b64(pub.getModulus())
                        + "\",\"e\":\"" + b64(pub.getPublicExponent()) + "\"}]}";
                server = HttpServer.create(new InetSocketAddress(0), 0);
                server.createContext("/.well-known/jwks.json", ex -> {
                    byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
                    ex.getResponseHeaders().add("Content-Type", "application/json");
                    ex.sendResponseHeaders(200, bytes.length);
                    ex.getResponseBody().write(bytes);
                    ex.close();
                });
                server.start();
            } catch (Exception ex) {
                throw new IllegalStateException("Failed to start test JWKS server", ex);
            }
        }
        String uri = "http://localhost:" + server.getAddress().getPort() + "/.well-known/jwks.json";
        registry.add("app.jwt.jwks-uri", () -> uri);
        registry.add("app.jwt.issuer", () -> "skillora-user-service");
        registry.add("app.jwt.audience", () -> "skillora-api");
        registry.add("app.service-token.audience", () -> "skillora-course-service");
    }

    static String bearer(String email, long userId, String role) {
        return "Bearer " + signUser(String.valueOf(userId), email, role, "skillora-user-service", "skillora-api", 3600);
    }

    static String signUser(String subject, String email, String role, String issuer, String audience, long ttlSeconds) {
        Instant now = Instant.now();
        return Jwts.builder()
                .header().keyId(KID).type("JWT").and()
                .subject(subject)
                .issuer(issuer)
                .audience().add(audience).and()
                .id(UUID.randomUUID().toString())
                .claim("email", email)
                .claim("role", role)
                .claim("typ", "user")
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(ttlSeconds)))
                .signWith(KEY_PAIR.getPrivate(), Jwts.SIG.RS256)
                .compact();
    }

    static String signService(String serviceId, String audience, long ttlSeconds) {
        Instant now = Instant.now();
        return Jwts.builder()
                .header().keyId(KID).type("JWT").and()
                .subject(serviceId)
                .issuer("skillora-user-service")
                .audience().add(audience).and()
                .id(UUID.randomUUID().toString())
                .claim("scope", "internal")
                .claim("typ", "service")
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(ttlSeconds)))
                .signWith(KEY_PAIR.getPrivate(), Jwts.SIG.RS256)
                .compact();
    }

    private static KeyPair generateKeyPair() {
        try {
            KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
            gen.initialize(2048);
            return gen.generateKeyPair();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static String b64(BigInteger value) {
        byte[] bytes = value.toByteArray();
        if (bytes.length > 1 && bytes[0] == 0) {
            byte[] stripped = new byte[bytes.length - 1];
            System.arraycopy(bytes, 1, stripped, 0, stripped.length);
            bytes = stripped;
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}

