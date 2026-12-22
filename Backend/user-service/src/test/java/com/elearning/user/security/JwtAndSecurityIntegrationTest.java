package com.elearning.user.security;

import com.elearning.user.config.ServiceClientProperties;
import com.elearning.user.dto.ServiceTokenRequest;
import com.elearning.user.dto.ServiceTokenResponse;
import com.elearning.user.event.UserEventPublisher;
import com.elearning.user.exception.InvalidCredentialsException;
import com.elearning.user.model.Role;
import com.elearning.user.model.User;
import com.elearning.user.model.UserStatus;
import com.elearning.user.repository.RoleRepository;
import com.elearning.user.repository.UserRepository;
import com.elearning.user.service.AuthService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mongodb.MongoTimeoutException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JwtAndSecurityIntegrationTest {

    @Test
    @SuppressWarnings("unchecked")
    void jwksExposesPublicKeyOnlyWithoutPrivateComponents() {
        RsaKeyProvider provider = new RsaKeyProvider("test-kid", "", "");
        Map<String, Object> jwkSet = provider.toJwkSet();

        List<Map<String, Object>> keys = (List<Map<String, Object>>) jwkSet.get("keys");
        assertThat(keys).hasSize(1);
        Map<String, Object> jwk = keys.get(0);
        assertThat(jwk.get("kty")).isEqualTo("RSA");
        assertThat(jwk.get("use")).isEqualTo("sig");
        assertThat(jwk.get("alg")).isEqualTo("RS256");
        assertThat(jwk.get("kid")).isEqualTo("test-kid");
        assertThat(jwk.get("n")).isNotNull();
        assertThat(jwk.get("e")).isNotNull();
        assertThat(jwk).doesNotContainKeys("d", "p", "q", "dp", "dq", "qi");
    }

    @Test
    void rs256UserTokenContainsAllRequiredClaimsAndValidatesStrictly() {
        RsaKeyProvider provider = new RsaKeyProvider("kid-1", "", "");
        JwtService jwtService = new JwtService(provider, 3600_000L, "skillora-user-service", "skillora-api");

        String token = jwtService.generateToken("user-123", "alice@skillora.tn", "STUDENT");
        Claims claims = jwtService.parseUserToken(token);

        assertThat(claims.getSubject()).isEqualTo("user-123");
        assertThat(claims.get("email", String.class)).isEqualTo("alice@skillora.tn");
        assertThat(claims.get("role", String.class)).isEqualTo("STUDENT");
        assertThat(claims.getIssuer()).isEqualTo("skillora-user-service");
        assertThat(claims.getAudience()).contains("skillora-api");
        assertThat(claims.getIssuedAt()).isNotNull();
        assertThat(claims.getExpiration()).isAfter(claims.getIssuedAt());
        assertThat(claims.getId()).isNotBlank();
        assertThat(claims.get("typ", String.class)).isEqualTo("user");
    }

    @Test
    void rejectsExpiredWrongIssuerWrongAudienceHs256AndServiceTokensOnUserEndpoints() {
        RsaKeyProvider provider = new RsaKeyProvider("kid-1", "", "");
        JwtService jwtService = new JwtService(provider, 3600_000L, "skillora-user-service", "skillora-api");

        JwtService shortLived = new JwtService(provider, -1000L, "skillora-user-service", "skillora-api");
        String expired = shortLived.generateToken("u1", "a@b.c", "STUDENT");
        assertThatThrownBy(() -> jwtService.parseUserToken(expired)).isInstanceOf(JwtException.class);

        JwtService wrongIssuer = new JwtService(provider, 60_000L, "evil-issuer", "skillora-api");
        String badIssuerToken = wrongIssuer.generateToken("u1", "a@b.c", "STUDENT");
        assertThatThrownBy(() -> jwtService.parseUserToken(badIssuerToken)).isInstanceOf(JwtException.class);

        JwtService wrongAud = new JwtService(provider, 60_000L, "skillora-user-service", "other-app");
        String badAudToken = wrongAud.generateToken("u1", "a@b.c", "STUDENT");
        assertThatThrownBy(() -> jwtService.parseUserToken(badAudToken)).isInstanceOf(JwtException.class);

        String hs256 = Jwts.builder()
                .subject("u1")
                .issuer("skillora-user-service")
                .audience().add("skillora-api").and()
                .claim("role", "ADMIN")
                .issuedAt(new Date())
                .expiration(Date.from(Instant.now().plusSeconds(60)))
                .signWith(Keys.hmacShaKeyFor("ChangeMeWithAVeryLongSecretKey_AtLeast32Chars!".getBytes(StandardCharsets.UTF_8)))
                .compact();
        assertThatThrownBy(() -> jwtService.parseUserToken(hs256)).isInstanceOf(JwtException.class);

        String serviceToken = jwtService.generateServiceToken(
                "payment-service", List.of("skillora-api", "skillora-classroom-service"), "internal", 300);
        assertThatThrownBy(() -> jwtService.parseUserToken(serviceToken)).isInstanceOf(JwtException.class);
    }

    @Test
    void serviceTokenEndpointIssuesValidInternalTokenAndRejectsBadSecret() {
        RsaKeyProvider provider = new RsaKeyProvider("kid-1", "", "");
        JwtService jwtService = new JwtService(provider, 3600_000L, "skillora-user-service", "skillora-api");
        ServiceClientProperties props = new ServiceClientProperties();
        ServiceClientProperties.ClientConfig client = new ServiceClientProperties.ClientConfig();
        client.setClientId("payment-service");
        client.setClientSecret("super-secret-value");
        client.setScope("internal");
        client.setAudiences(List.of("skillora-payment-service", "skillora-classroom-service"));
        props.setClients(List.of(client));

        AuthService authService = new AuthService(
                mock(UserRepository.class),
                mock(RoleRepository.class),
                new BCryptPasswordEncoder(),
                jwtService,
                mock(UserEventPublisher.class),
                props);

        ServiceTokenResponse resp = authService.issueServiceToken(
                new ServiceTokenRequest("payment-service", "super-secret-value"));
        assertThat(resp.getTokenType()).isEqualTo("Bearer");
        assertThat(resp.getExpiresIn()).isEqualTo(300L);
        Claims parsed = jwtService.parse(resp.getAccessToken());
        assertThat(parsed.getSubject()).isEqualTo("payment-service");
        assertThat(parsed.get("scope", String.class)).isEqualTo("internal");
        assertThat(parsed.get("typ", String.class)).isEqualTo("service");
        assertThat(parsed.getAudience()).contains("skillora-payment-service", "skillora-classroom-service");

        assertThatThrownBy(() -> authService.issueServiceToken(
                new ServiceTokenRequest("payment-service", "wrong-secret")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void jwtAuthFilterReturns503WhenMongoUnavailableInsteadOf401() throws Exception {
        RsaKeyProvider provider = new RsaKeyProvider("kid-1", "", "");
        JwtService jwtService = new JwtService(provider, 3600_000L, "skillora-user-service", "skillora-api");
        UserRepository userRepository = mock(UserRepository.class);
        RoleRepository roleRepository = mock(RoleRepository.class);
        when(userRepository.findById("user-123")).thenThrow(new MongoTimeoutException("Mongo down"));

        JwtAuthFilter filter = new JwtAuthFilter(jwtService, userRepository, roleRepository, new ObjectMapper());
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/v1/users/me");
        req.setServletPath("/api/v1/users/me");
        req.addHeader("Authorization", "Bearer " + jwtService.generateToken("user-123", "u@test.com", "STUDENT"));
        MockHttpServletResponse res = new MockHttpServletResponse();

        filter.doFilter(req, res, new MockFilterChain());

        assertThat(res.getStatus()).isEqualTo(503);
        assertThat(res.getContentAsString()).contains("503");
        SecurityContextHolder.clearContext();
    }

    @Test
    void jwtAuthFilterSkipsAuthEndpointsEvenWithInactiveBearerToken() throws Exception {
        RsaKeyProvider provider = new RsaKeyProvider("kid-1", "", "");
        JwtService jwtService = new JwtService(provider, 3600_000L, "skillora-user-service", "skillora-api");
        UserRepository userRepository = mock(UserRepository.class);
        RoleRepository roleRepository = mock(RoleRepository.class);
        User inactive = User.builder().id("u-inactive").status(UserStatus.INACTIVE).build();
        when(userRepository.findById("u-inactive")).thenReturn(Optional.of(inactive));

        JwtAuthFilter filter = new JwtAuthFilter(jwtService, userRepository, roleRepository, new ObjectMapper());
        MockHttpServletRequest loginReq = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        loginReq.setServletPath("/api/v1/auth/login");
        loginReq.addHeader("Authorization", "Bearer " + jwtService.generateToken("u-inactive", "x@y.z", "STUDENT"));
        MockHttpServletResponse res = new MockHttpServletResponse();

        filter.doFilter(loginReq, res, new MockFilterChain());

        assertThat(res.getStatus()).isEqualTo(200);
        SecurityContextHolder.clearContext();
    }

    @Test
    void jwtAuthFilterReturns403ForInactiveUserOnProtectedEndpoint() throws Exception {
        RsaKeyProvider provider = new RsaKeyProvider("kid-1", "", "");
        JwtService jwtService = new JwtService(provider, 3600_000L, "skillora-user-service", "skillora-api");
        UserRepository userRepository = mock(UserRepository.class);
        RoleRepository roleRepository = mock(RoleRepository.class);
        User inactive = User.builder().id("u-inactive").roleId("r1").status(UserStatus.INACTIVE).build();
        when(userRepository.findById("u-inactive")).thenReturn(Optional.of(inactive));
        when(roleRepository.findById("r1")).thenReturn(Optional.of(Role.builder().id("r1").name("STUDENT").build()));

        JwtAuthFilter filter = new JwtAuthFilter(jwtService, userRepository, roleRepository, new ObjectMapper());
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/v1/users/me");
        req.setServletPath("/api/v1/users/me");
        req.addHeader("Authorization", "Bearer " + jwtService.generateToken("u-inactive", "x@y.z", "STUDENT"));
        MockHttpServletResponse res = new MockHttpServletResponse();

        filter.doFilter(req, res, new MockFilterChain());

        assertThat(res.getStatus()).isEqualTo(403);
        SecurityContextHolder.clearContext();
    }
}

