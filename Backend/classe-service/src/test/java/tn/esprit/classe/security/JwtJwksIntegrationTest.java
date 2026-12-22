package tn.esprit.classe.security;

import com.sun.net.httpserver.HttpServer;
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
    void acceptsValidUserTokenOnExternalRoutesAndRejectsOnInternal() throws Exception {
        JwtAuthFilter filter = new JwtAuthFilter(
                jwksUri, "skillora-user-service", "skillora-api", "skillora-classroom-service");

        SecurityContextHolder.clearContext();
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/v1/classes");
        req.setServletPath("/api/v1/classes");
        req.addHeader("Authorization", "Bearer " + sign("u-1", "TEACHER", "skillora-api", "user", null, 3600));
        filter.doFilter(req, new MockHttpServletResponse(), new MockFilterChain());
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication().getAuthorities())
                .extracting("authority").containsExactly("ROLE_TEACHER");

        // User token rejected on /api/v1/internal/**
        SecurityContextHolder.clearContext();
        MockHttpServletRequest internalReq = new MockHttpServletRequest("GET", "/api/v1/internal/enrollments/eligibility");
        internalReq.setServletPath("/api/v1/internal/enrollments/eligibility");
        internalReq.addHeader("Authorization", "Bearer " + sign("u-1", "ADMIN", "skillora-api", "user", null, 3600));
        filter.doFilter(internalReq, new MockHttpServletResponse(), new MockFilterChain());
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();

        // Service token accepted on /api/v1/internal/**
        SecurityContextHolder.clearContext();
        MockHttpServletRequest svcReq = new MockHttpServletRequest("GET", "/api/v1/internal/enrollments/eligibility");
        svcReq.setServletPath("/api/v1/internal/enrollments/eligibility");
        svcReq.addHeader("Authorization", "Bearer " + sign("payment-service", null, "skillora-classroom-service", "service", "internal", 300));
        filter.doFilter(svcReq, new MockHttpServletResponse(), new MockFilterChain());
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication().getAuthorities())
                .extracting("authority").containsExactly("ROLE_INTERNAL");
    }

    private static String sign(String sub, String role, String aud, String typ, String scope, long ttl) {
        Instant now = Instant.now();
        var b = Jwts.builder()
                .header().keyId("k1").type("JWT").and()
                .subject(sub).issuer("skillora-user-service").audience().add(aud).and()
                .id(UUID.randomUUID().toString())
                .claim("typ", typ)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(ttl)));
        if (role != null) b.claim("role", role);
        if (scope != null) b.claim("scope", scope);
        return b.signWith(keyPair.getPrivate(), Jwts.SIG.RS256).compact();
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
