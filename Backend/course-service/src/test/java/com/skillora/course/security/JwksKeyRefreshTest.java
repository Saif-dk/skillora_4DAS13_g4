package com.skillora.course.security;

import com.sun.net.httpserver.HttpServer;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.SignatureException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwksKeyRefreshTest {

    private HttpServer server;
    private String jwksUri;
    private final AtomicReference<RSAPublicKey> activeKey = new AtomicReference<>();
    private final AtomicInteger hitCount = new AtomicInteger();

    @BeforeEach
    void setUp() throws Exception {
        server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/.well-known/jwks.json", exchange -> {
            hitCount.incrementAndGet();
            String body = toJwksJson("skillora-key-1", activeKey.get());
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        jwksUri = "http://127.0.0.1:" + server.getAddress().getPort() + "/.well-known/jwks.json";
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void refreshesCacheOnSignatureFailureWhenSameKidRotates() throws Exception {
        KeyPair keyA = generateRsa();
        KeyPair keyB = generateRsa();
        activeKey.set((RSAPublicKey) keyA.getPublic());

        JwksKeyProvider provider = new JwksKeyProvider(jwksUri, Duration.ZERO);
        JwtService jwtService = new JwtService(provider, "skillora-user-service", "skillora-api", "skillora-course-service");

        String tokenA = sign(keyA, "skillora-key-1", "teacher-1", "TEACHER");
        assertThat(jwtService.parseAndBuildUser(tokenA).role()).isEqualTo("TEACHER");
        assertThat(hitCount.get()).isEqualTo(1);

        // Rotate RSA keypair reusing the exact same kid
        activeKey.set((RSAPublicKey) keyB.getPublic());
        String tokenB = sign(keyB, "skillora-key-1", "teacher-1", "TEACHER");

        assertThat(jwtService.parseAndBuildUser(tokenB).role()).isEqualTo("TEACHER");
        assertThat(hitCount.get()).isEqualTo(2);
    }

    @Test
    void rejectsForgedTokenAndRespectsRefreshCooldown() throws Exception {
        KeyPair keyA = generateRsa();
        KeyPair forgedKey = generateRsa();
        activeKey.set((RSAPublicKey) keyA.getPublic());

        JwksKeyProvider provider = new JwksKeyProvider(jwksUri, Duration.ofSeconds(30));
        JwtService jwtService = new JwtService(provider, "skillora-user-service", "skillora-api", "skillora-course-service");

        String validToken = sign(keyA, "skillora-key-1", "teacher-1", "TEACHER");
        assertThat(jwtService.parseAndBuildUser(validToken).role()).isEqualTo("TEACHER");
        assertThat(hitCount.get()).isEqualTo(1);

        String forgedToken = sign(forgedKey, "skillora-key-1", "teacher-1", "ADMIN");
        assertThatThrownBy(() -> jwtService.parseAndBuildUser(forgedToken))
                .isInstanceOf(SignatureException.class);
        assertThatThrownBy(() -> jwtService.parseAndBuildUser(forgedToken))
                .isInstanceOf(SignatureException.class);

        // Cooldown prevents forged tokens from hammering JWKS endpoint
        assertThat(hitCount.get()).isEqualTo(1);
    }

    private static KeyPair generateRsa() throws Exception {
        KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
        gen.initialize(2048);
        return gen.generateKeyPair();
    }

    private static String sign(KeyPair kp, String kid, String sub, String role) {
        Instant now = Instant.now();
        return Jwts.builder()
                .header().keyId(kid).type("JWT").and()
                .issuer("skillora-user-service")
                .subject(sub)
                .audience().add("skillora-api").and()
                .claim("role", role)
                .claim("typ", "user")
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(300)))
                .signWith(kp.getPrivate(), Jwts.SIG.RS256)
                .compact();
    }

    private static String toJwksJson(String kid, RSAPublicKey key) {
        return "{\"keys\":[{\"kty\":\"RSA\",\"use\":\"sig\",\"alg\":\"RS256\",\"kid\":\"" + kid
                + "\",\"n\":\"" + b64u(key.getModulus()) + "\",\"e\":\"" + b64u(key.getPublicExponent()) + "\"}]}";
    }

    private static String b64u(BigInteger value) {
        byte[] bytes = value.toByteArray();
        if (bytes.length > 1 && bytes[0] == 0) {
            byte[] stripped = new byte[bytes.length - 1];
            System.arraycopy(bytes, 1, stripped, 0, stripped.length);
            bytes = stripped;
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
