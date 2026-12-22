package tn.esprit.skillora.payment.web;

import jakarta.validation.constraints.NotBlank;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.skillora.payment.dto.PaymentOwnershipResponse;
import tn.esprit.skillora.payment.service.PaymentService;

@RestController
@Validated
@RequestMapping("/api/v1/internal/payments")
public class InternalPaymentController {

    private final PaymentService paymentService;

    public InternalPaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @GetMapping("/{paymentId}/ownership")
    public PaymentOwnershipResponse ownership(
            @PathVariable Long paymentId,
            @RequestParam @NotBlank String userId) {
        return paymentService.getOwnership(paymentId, userId);
    }
}
