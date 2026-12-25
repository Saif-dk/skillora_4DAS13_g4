
package tn.esprit.skillora.payment.web;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import tn.esprit.skillora.payment.domain.RefundStatus;
import tn.esprit.skillora.payment.dto.PageResponse;
import tn.esprit.skillora.payment.dto.RefundDecisionRequest;
import tn.esprit.skillora.payment.dto.RefundResponse;
import tn.esprit.skillora.payment.security.AuthUser;
import tn.esprit.skillora.payment.service.RefundService;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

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
            @RequestParam(name = "status", required = false)
            RefundStatus status,
            @PageableDefault(
                    size = 20,
                    sort = "requestedAt",
                    direction = Sort.Direction.DESC
            )
            Pageable pageable
    ) {
        return refundService.listRequests(status, pageable);
    }

    @GetMapping("/{id}")
    public RefundResponse get(@PathVariable("id") Long id) {
        return refundService.getRequest(id);
    }

    @PostMapping("/{id}/approve")
    public RefundResponse approve(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal AuthUser admin
    ) {
        return refundService.approve(id, admin.userId());
    }

    @PostMapping("/{id}/reject")
    public RefundResponse reject(
            @PathVariable("id") Long id,
            @Valid @RequestBody RefundDecisionRequest request,
            @AuthenticationPrincipal AuthUser admin
    ) {
        return refundService.reject(
                id,
                admin.userId(),
                request.reason()
        );
    }
}
