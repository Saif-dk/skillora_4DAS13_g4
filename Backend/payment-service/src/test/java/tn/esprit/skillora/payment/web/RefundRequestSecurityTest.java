package tn.esprit.skillora.payment.web;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import tn.esprit.skillora.payment.config.SecurityConfig;
import tn.esprit.skillora.payment.security.JwtAuthFilter;
import tn.esprit.skillora.payment.security.JwtService;
import tn.esprit.skillora.payment.security.ServiceTokenVerifier;
import tn.esprit.skillora.payment.service.RefundService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RefundRequestController.class)
@Import({SecurityConfig.class, JwtAuthFilter.class, JwtService.class, ServiceTokenVerifier.class})
@TestPropertySource(properties = "app.jwt.secret=PaymentWorkflowTestSecretKeyAtLeast32Chars!")
class RefundRequestSecurityTest {

    private static final String SECRET = "PaymentWorkflowTestSecretKeyAtLeast32Chars!";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private RefundService refundService;

    @Test
    void refundReviewRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/refund-requests"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void studentCannotAccessAdminRefundQueue() throws Exception {
        mockMvc.perform(get("/api/refund-requests")
                        .header("Authorization", "Bearer " + token("STUDENT")))
                .andExpect(status().isForbidden());
    }

    private String token(String role) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject("user-1")
                .claim("email", "user@example.test")
                .claim("role", role)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(600)))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }
}
