package tn.esprit.skillora.payment.web;

import tn.esprit.skillora.payment.domain.PaymentStatus;
import tn.esprit.skillora.payment.dto.InitiatePaymentRequest;
import tn.esprit.skillora.payment.dto.PageResponse;
import tn.esprit.skillora.payment.dto.PaymentResponse;
import tn.esprit.skillora.payment.dto.PaymentStatusResponse;
import tn.esprit.skillora.payment.dto.RefundRequest;
import tn.esprit.skillora.payment.dto.RefundResponse;
import tn.esprit.skillora.payment.service.PaymentService;
import tn.esprit.skillora.payment.service.RefundService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;
    private final RefundService refundService;

    public PaymentController(PaymentService paymentService, RefundService refundService) {
        this.paymentService = paymentService;
        this.refundService = refundService;
    }

    /** Initiate a payment (201, 400, 409, 502). */
    @PostMapping
    public ResponseEntity<PaymentResponse> initiate(@Valid @RequestBody InitiatePaymentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(paymentService.initiate(request));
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
    public PaymentStatusResponse status(@PathVariable("id") Long id) {
        return paymentService.getStatus(id);
    }

    /** Full payment details (200, 404). */
    @GetMapping("/{id}")
    public PaymentResponse get(@PathVariable("id") Long id) {
        return paymentService.getPayment(id);
    }

    /** Refund, full or partial (200, 400, 404, 409, 502). */
    @PostMapping("/{id}/refund")
    public RefundResponse refund(@PathVariable("id") Long id, @Valid @RequestBody RefundRequest request) {
        return refundService.refund(id, request);
    }
}
