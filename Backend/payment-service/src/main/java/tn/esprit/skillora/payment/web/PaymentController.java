
package tn.esprit.skillora.payment.web;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import tn.esprit.skillora.payment.domain.PaymentStatus;
import tn.esprit.skillora.payment.dto.InitiatePaymentRequest;
import tn.esprit.skillora.payment.dto.InvoiceResponse;
import tn.esprit.skillora.payment.dto.PageResponse;
import tn.esprit.skillora.payment.dto.PaymentDecisionRequest;
import tn.esprit.skillora.payment.dto.PaymentResponse;
import tn.esprit.skillora.payment.dto.PaymentStatusResponse;
import tn.esprit.skillora.payment.dto.RefundRequest;
import tn.esprit.skillora.payment.dto.RefundResponse;
import tn.esprit.skillora.payment.security.AuthUser;
import tn.esprit.skillora.payment.service.InvoiceService;
import tn.esprit.skillora.payment.service.PaymentService;
import tn.esprit.skillora.payment.service.PaymentSettlementService;
import tn.esprit.skillora.payment.service.RefundService;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;
    private final PaymentSettlementService settlementService;
    private final RefundService refundService;
    private final InvoiceService invoiceService;

    public PaymentController(
            PaymentService paymentService,
            PaymentSettlementService settlementService,
            RefundService refundService,
            InvoiceService invoiceService
    ) {
        this.paymentService = paymentService;
        this.settlementService = settlementService;
        this.refundService = refundService;
        this.invoiceService = invoiceService;
    }

    /**
     * Student submits an enrollment payment request.
     */
    @PostMapping
    public ResponseEntity<PaymentResponse> initiate(
            @Valid @RequestBody InitiatePaymentRequest request,
            @Parameter(
                    name = "Idempotency-Key",
                    required = true,
                    description = "Client-generated key reused only for retries of this exact request"
            )
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @AuthenticationPrincipal AuthUser requester
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(paymentService.initiate(
                        request,
                        requester,
                        idempotencyKey
                ));
    }
    /**
     * Authenticated user views only their own payments.
     */
    @GetMapping("/mine")
    @SecurityRequirement(name = "bearerAuth")
    public PageResponse<PaymentResponse> myPayments(
            @AuthenticationPrincipal AuthUser requester,
            @PageableDefault(
                    size = 20,
                    sort = "createdAt",
                    direction = Sort.Direction.DESC
            )
            Pageable pageable
    ) {
        return paymentService.getMyPayments(requester, pageable);
    }
    /**
     * Admin payment requests list.
     */
    @GetMapping
    public PageResponse<PaymentResponse> search(
            @RequestParam(name = "status", required = false)
            PaymentStatus status,
            @RequestParam(name = "studentId", required = false)
            String studentId,
            @PageableDefault(
                    size = 20,
                    sort = "createdAt",
                    direction = Sort.Direction.DESC
            )
            Pageable pageable
    ) {
        return paymentService.search(status, studentId, pageable);
    }

    /**
     * Admin approves a pending payment request.
     */
    @PostMapping("/{id}/approve")
    @SecurityRequirement(name = "bearerAuth")
    public PaymentResponse approve(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal AuthUser admin
    ) {
        settlementService.approve(id);
        return paymentService.getPayment(id, admin);
    }

    /**
     * Admin rejects a pending payment request.
     */
    @PostMapping("/{id}/reject")
    @SecurityRequirement(name = "bearerAuth")
    public PaymentResponse reject(
            @PathVariable("id") Long id,
            @Valid @RequestBody PaymentDecisionRequest request,
            @AuthenticationPrincipal AuthUser admin
    ) {
        settlementService.reject(id, request.reason());
        return paymentService.getPayment(id, admin);
    }

    @GetMapping("/{id}/status")
    public PaymentStatusResponse status(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal AuthUser requester
    ) {
        return paymentService.getStatus(id, requester);
    }

    @GetMapping("/{id}")
    public PaymentResponse get(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal AuthUser requester
    ) {
        return paymentService.getPayment(id, requester);
    }

    @GetMapping("/{id}/invoice")
    public InvoiceResponse invoice(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal AuthUser requester
    ) {
        return invoiceService.getInvoiceByPayment(id, requester);
    }

    /**
     * Student requests a refund for their own approved payment.
     */
    @PostMapping("/{id}/refund-requests")
    @SecurityRequirement(name = "bearerAuth")
    public ResponseEntity<RefundResponse> requestRefund(
            @PathVariable("id") Long id,
            @Valid @RequestBody RefundRequest request,
            @AuthenticationPrincipal AuthUser requester
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(refundService.createRequest(
                        id,
                        request,
                        requester
                ));
    }

    @GetMapping("/{id}/refunds")
    @SecurityRequirement(name = "bearerAuth")
    public PageResponse<RefundResponse> refunds(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal AuthUser requester,
            @PageableDefault(
                    size = 20,
                    sort = "requestedAt",
                    direction = Sort.Direction.DESC
            )
            Pageable pageable
    ) {
        return refundService.listPaymentRefunds(
                id,
                requester,
                pageable
        );
    }
}
