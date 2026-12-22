package tn.esprit.skillora.payment.web;

import tn.esprit.skillora.payment.config.SecurityConfig;
import tn.esprit.skillora.payment.dto.PaymentOwnershipResponse;
import tn.esprit.skillora.payment.domain.PaymentStatus;
import tn.esprit.skillora.payment.security.JwtAuthFilter;
import tn.esprit.skillora.payment.security.JwtService;
import tn.esprit.skillora.payment.security.ServiceIdentity;
import tn.esprit.skillora.payment.security.ServiceTokenVerifier;
import tn.esprit.skillora.payment.service.PaymentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(InternalPaymentController.class)
@Import({SecurityConfig.class, JwtAuthFilter.class, JwtService.class})
@TestPropertySource(properties = "app.jwt.secret=PaymentWorkflowTestSecretKeyAtLeast32Chars!")
class InternalPaymentApiSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PaymentService paymentService;

    @MockBean
    private ServiceTokenVerifier serviceTokenVerifier;

    @Test
    void internalOwnershipRequiresAServiceToken() throws Exception {
        mockMvc.perform(get("/api/v1/internal/payments/8/ownership").param("userId", "student-1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void serviceTokenCanReadOnlyTheOwnershipContract() throws Exception {
        when(serviceTokenVerifier.verify("service-token"))
                .thenReturn(new ServiceIdentity("skillora-complaint-service"));
        when(paymentService.getOwnership(8L, "student-1"))
                .thenReturn(new PaymentOwnershipResponse(true, true, PaymentStatus.SUCCESS,
                        new BigDecimal("40.00")));

        mockMvc.perform(get("/api/v1/internal/payments/8/ownership")
                        .param("userId", "student-1")
                        .header("Authorization", "Bearer service-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exists").value(true))
                .andExpect(jsonPath("$.ownedByUser").value(true))
                .andExpect(jsonPath("$.status").value("SUCCESS"));
    }
}
