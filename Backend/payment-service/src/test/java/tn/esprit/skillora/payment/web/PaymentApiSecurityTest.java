package tn.esprit.skillora.payment.web;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import tn.esprit.skillora.payment.config.SecurityConfig;
import tn.esprit.skillora.payment.domain.PaymentStatus;
import tn.esprit.skillora.payment.dto.PageResponse;
import tn.esprit.skillora.payment.dto.PaymentResponse;
import tn.esprit.skillora.payment.dto.PaymentStatusResponse;
import tn.esprit.skillora.payment.security.AuthUser;
import tn.esprit.skillora.payment.security.JwtAuthFilter;
import tn.esprit.skillora.payment.security.JwtService;
import tn.esprit.skillora.payment.security.ServiceTokenVerifier;
import tn.esprit.skillora.payment.service.InvoiceService;
import tn.esprit.skillora.payment.service.PaymentService;
import tn.esprit.skillora.payment.service.RefundService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PaymentController.class)
@Import({SecurityConfig.class, JwtAuthFilter.class, JwtService.class, ServiceTokenVerifier.class})
@TestPropertySource(properties = "app.jwt.secret=PaymentWorkflowTestSecretKeyAtLeast32Chars!")
class PaymentApiSecurityTest {

    private static final String SECRET = "PaymentWorkflowTestSecretKeyAtLeast32Chars!";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PaymentService paymentService;

    @MockBean
    private RefundService refundService;

    @MockBean
    private InvoiceService invoiceService;

    @Test
    void paymentEndpointRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/payments/1/status"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void validJwtCanAccessPaymentEndpoint() throws Exception {
        when(paymentService.getStatus(eq(1L), any(AuthUser.class))).thenReturn(
                new PaymentStatusResponse(1L, PaymentStatus.PENDING, Instant.now()));

        mockMvc.perform(get("/api/payments/1/status")
                        .header("Authorization", "Bearer " + token("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void paymentListIsAdminOnly() throws Exception {
        mockMvc.perform(get("/api/payments")
                        .header("Authorization", "Bearer " + token("STUDENT")))
                .andExpect(status().isForbidden());

        when(paymentService.search(isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageResponse<PaymentResponse>(List.of(), 0, 20, 0, 0));
        mockMvc.perform(get("/api/payments")
                        .header("Authorization", "Bearer " + token("ADMIN")))
                .andExpect(status().isOk());
    }

    private String token(String role) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject("student-1")
                .claim("email", "student@example.test")
                .claim("role", role)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(600)))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }
}
