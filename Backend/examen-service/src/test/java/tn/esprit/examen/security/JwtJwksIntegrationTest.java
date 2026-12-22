package tn.esprit.examen.security;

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
    void authenticatesValidTokenAndClearsContextOnInvalidToken() throws Exception {
        SecurityContextHolder.clearContext();
        JwtAuthFilter filter = new JwtAuthFilter(jwksUri, "skillora-user-service", "skillora-api");

        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/examens");
        req.setServletPath("/api/examens");
        req.addHeader("Authorization", "Bearer " + sign("u-9", "TEACHER", "skillora-user-service", "skillora-api", 3600));
        filter.doFilter(req, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication().getAuthorities())
                .extracting("authority").containsExactly("ROLE_TEACHER");

        SecurityContextHolder.clearContext();
        MockHttpServletRequest badReq = new MockHttpServletRequest("GET", "/api/examens");
        badReq.setServletPath("/api/examens");
        badReq.addHeader("Authorization", "Bearer " + sign("u-9", "ADMIN", "wrong-iss", "skillora-api", 3600));
        filter.doFilter(badReq, new MockHttpServletResponse(), new MockFilterChain());
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    private static String sign(String sub, String role, String iss, String aud, long ttl) {
        Instant now = Instant.now();
        return Jwts.builder()
                .header().keyId("k1").type("JWT").and()
                .subject(sub).issuer(iss).audience().add(aud).and()
                .id(UUID.randomUUID().toString())
                .claim("role", role).claim("typ", "user")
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

