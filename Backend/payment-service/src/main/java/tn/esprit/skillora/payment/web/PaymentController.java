package tn.esprit.skillora.payment.web;

import tn.esprit.skillora.payment.domain.PaymentStatus;
import tn.esprit.skillora.payment.dto.InitiatePaymentRequest;
import tn.esprit.skillora.payment.dto.InvoiceResponse;
import tn.esprit.skillora.payment.dto.PageResponse;
import tn.esprit.skillora.payment.dto.PaymentResponse;
import tn.esprit.skillora.payment.dto.PaymentStatusResponse;
import tn.esprit.skillora.payment.dto.RefundRequest;
import tn.esprit.skillora.payment.dto.RefundResponse;
import tn.esprit.skillora.payment.service.InvoiceService;
import tn.esprit.skillora.payment.service.PaymentService;
import tn.esprit.skillora.payment.service.RefundService;
import tn.esprit.skillora.payment.security.AuthUser;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;
    private final RefundService refundService;
    private final InvoiceService invoiceService;

    public PaymentController(PaymentService paymentService, RefundService refundService,
                             InvoiceService invoiceService) {
        this.paymentService = paymentService;
        this.refundService = refundService;
        this.invoiceService = invoiceService;
    }

    /** Initiate a payment (201, 400, 409, 502). */
    @PostMapping
    public ResponseEntity<PaymentResponse> initiate(
            @Valid @RequestBody InitiatePaymentRequest request,
            @Parameter(name = "Idempotency-Key", required = true,
                    description = "Client-generated key reused only for retries of this exact request")
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @AuthenticationPrincipal AuthUser requester) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(paymentService.initiate(request, requester, idempotencyKey));
    }

    /** List / history of payments, filters: ?status=SUCCESS&studentId=... (200). */
    @GetMapping
    public PageResponse<PaymentResponse> search(
            @RequestParam(name = "status", required = false) PaymentStatus status,
            @RequestParam(name = "studentId", required = false) String studentId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return paymentService.search(status, studentId, pageable);
    }

    /** Payment status (200, 404). */
    @GetMapping("/{id}/status")
    public PaymentStatusResponse status(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal AuthUser requester) {
        return paymentService.getStatus(id, requester);
    }

    /** Full payment details (200, 404). */
    @GetMapping("/{id}")
    public PaymentResponse get(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal AuthUser requester) {
        return paymentService.getPayment(id, requester);
    }

    /** Get the invoice issued for a payment (200, 404). */
    @GetMapping("/{id}/invoice")
    public InvoiceResponse invoice(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal AuthUser requester) {
        return invoiceService.getInvoiceByPayment(id, requester);
    }

    /** Submit a refund request for the authenticated student's own payment. */
    @PostMapping("/{id}/refund-requests")
    @SecurityRequirement(name = "bearerAuth")
    public ResponseEntity<RefundResponse> requestRefund(
            @PathVariable("id") Long id,
            @Valid @RequestBody RefundRequest request,
            @AuthenticationPrincipal AuthUser requester) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(refundService.createRequest(id, request, requester));
    }

    /** Refund request history for the payment owner or an admin. */
    @GetMapping("/{id}/refunds")
    @SecurityRequirement(name = "bearerAuth")
    public PageResponse<RefundResponse> refunds(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal AuthUser requester,
            @PageableDefault(size = 20, sort = "requestedAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return refundService.listPaymentRefunds(id, requester, pageable);
    }
}
