package tn.esprit.skillora.payment.web;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import tn.esprit.skillora.payment.config.SecurityConfig;
import tn.esprit.skillora.payment.dto.InvoiceResponse;
import tn.esprit.skillora.payment.dto.PageResponse;
import tn.esprit.skillora.payment.security.JwtAuthFilter;
import tn.esprit.skillora.payment.security.JwtService;
import tn.esprit.skillora.payment.security.ServiceTokenVerifier;
import tn.esprit.skillora.payment.service.InvoiceService;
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
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(InvoiceController.class)
@Import({SecurityConfig.class, JwtAuthFilter.class, JwtService.class, ServiceTokenVerifier.class})
@TestPropertySource(properties = "app.jwt.secret=PaymentWorkflowTestSecretKeyAtLeast32Chars!")
class InvoiceApiSecurityTest {

    private static final String SECRET = "PaymentWorkflowTestSecretKeyAtLeast32Chars!";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private InvoiceService invoiceService;

    @Test
    void invoiceListIsAdminOnlyAndCanListAllWithoutStudentFilter() throws Exception {
        mockMvc.perform(get("/api/invoices")
                        .header("Authorization", "Bearer " + token("STUDENT")))
                .andExpect(status().isForbidden());

        when(invoiceService.search(isNull(), any(Pageable.class)))
                .thenReturn(new PageResponse<InvoiceResponse>(List.of(), 0, 20, 0, 0));
        mockMvc.perform(get("/api/invoices")
                        .header("Authorization", "Bearer " + token("ADMIN")))
                .andExpect(status().isOk());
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
