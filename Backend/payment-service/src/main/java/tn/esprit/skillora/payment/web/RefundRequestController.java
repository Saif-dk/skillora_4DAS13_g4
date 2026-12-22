package tn.esprit.skillora.payment.web;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import tn.esprit.skillora.payment.domain.RefundStatus;
import tn.esprit.skillora.payment.dto.PageResponse;
import tn.esprit.skillora.payment.dto.RefundDecisionRequest;
import tn.esprit.skillora.payment.dto.RefundResponse;
import tn.esprit.skillora.payment.service.RefundService;
import tn.esprit.skillora.payment.security.AuthUser;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/refund-requests")
@SecurityRequirement(name = "bearerAuth")
public class RefundRequestController {

    private final RefundService refundService;

    public RefundRequestController(RefundService refundService) {
        this.refundService = refundService;
    }

    @GetMapping
    public PageResponse<RefundResponse> list(
            @RequestParam(name = "status", required = false) RefundStatus status,
            @PageableDefault(size = 20, sort = "requestedAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return refundService.listRequests(status, pageable);
    }

    @GetMapping("/{id}")
    public RefundResponse get(@PathVariable("id") Long id) {
        return refundService.getRequest(id);
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<RefundResponse> approve(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal AuthUser admin) {
        RefundResponse response = refundService.approve(id, admin.userId());
        if (response.status() == RefundStatus.FAILED) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(response);
        }
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{id}/reject")
    public RefundResponse reject(
            @PathVariable("id") Long id,
            @Valid @RequestBody RefundDecisionRequest request,
            @AuthenticationPrincipal AuthUser admin) {
        return refundService.reject(id, admin.userId(), request.reason());
    }
}
