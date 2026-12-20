package com.elearning.complaint.security;

import com.sun.net.httpserver.HttpServer;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtJwksIntegrationTest {

    private static KeyPair keyPair;
    private static HttpServer server;
    private static String jwksUri;

    @BeforeAll
    static void startJwks() throws Exception {
        KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
        gen.initialize(2048);
        keyPair = gen.generateKeyPair();
        RSAPublicKey pub = (RSAPublicKey) keyPair.getPublic();
        String json = "{\"keys\":[{\"kty\":\"RSA\",\"use\":\"sig\",\"alg\":\"RS256\",\"kid\":\"k1\",\"n\":\""
                + b64(pub.getModulus()) + "\",\"e\":\"" + b64(pub.getPublicExponent()) + "\"}]}";
        server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/.well-known/jwks.json", ex -> {
            byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(200, bytes.length);
            ex.getResponseBody().write(bytes);
            ex.close();
        });
        server.start();
        jwksUri = "http://localhost:" + server.getAddress().getPort() + "/.well-known/jwks.json";
    }

    @AfterAll
    static void stopJwks() {
        if (server != null) server.stop(0);
    }

    @Test
    void validatesRs256TokenFromJwksAndEnforcesClaims() {
        JwtService service = new JwtService(jwksUri, "skillora-user-service", "skillora-api");

        AuthUser user = service.extractAuthUser(
                sign("u-42", "student@skillora.tn", "STUDENT", "skillora-user-service", "skillora-api", "user", 3600));
        assertThat(user.userId()).isEqualTo("u-42");
        assertThat(user.role()).isEqualTo("STUDENT");

        assertThatThrownBy(() -> service.extractAuthUser(
                sign("u-42", "s@t.tn", "ADMIN", "bad-iss", "skillora-api", "user", 3600)))
                .isInstanceOf(JwtException.class);
        assertThatThrownBy(() -> service.extractAuthUser(
                sign("u-42", "s@t.tn", "ADMIN", "skillora-user-service", "bad-aud", "user", 3600)))
                .isInstanceOf(JwtException.class);
        assertThatThrownBy(() -> service.extractAuthUser(
                sign("u-42", "s@t.tn", "ADMIN", "skillora-user-service", "skillora-api", "user", -10)))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void filterReturns503WhenJwksUnreachable() throws Exception {
        JwtAuthFilter filter = new JwtAuthFilter(
                new JwtService("http://127.0.0.1:1/nope", "skillora-user-service", "skillora-api"));
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/v1/complaints");
        req.setServletPath("/api/v1/complaints");
        req.addHeader("Authorization", "Bearer " + sign("u-1", "a@b.c", "STUDENT", "skillora-user-service", "skillora-api", "user", 3600));
        MockHttpServletResponse res = new MockHttpServletResponse();

        filter.doFilter(req, res, new MockFilterChain());

        assertThat(res.getStatus()).isEqualTo(503);
        SecurityContextHolder.clearContext();
    }

    private static String sign(String sub, String email, String role, String iss, String aud, String typ, long ttl) {
        Instant now = Instant.now();
        return Jwts.builder()
                .header().keyId("k1").type("JWT").and()
                .subject(sub).issuer(iss).audience().add(aud).and()
                .id(UUID.randomUUID().toString())
                .claim("email", email).claim("role", role).claim("typ", typ)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(ttl)))
                .signWith(keyPair.getPrivate(), Jwts.SIG.RS256)
                .compact();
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

