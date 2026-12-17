package tn.esprit.skillora.payment.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.skillora.payment.domain.PaymentStatus;
import tn.esprit.skillora.payment.dto.InitiatePaymentRequest;
import tn.esprit.skillora.payment.dto.PageResponse;
import tn.esprit.skillora.payment.dto.PaymentResponse;
import tn.esprit.skillora.payment.dto.PaymentStatusResponse;
import tn.esprit.skillora.payment.dto.RefundRequest;
import tn.esprit.skillora.payment.dto.RefundResponse;
import tn.esprit.skillora.payment.exception.BadRequestException;
import tn.esprit.skillora.payment.security.AuthUser;
import tn.esprit.skillora.payment.service.PaymentService;
import tn.esprit.skillora.payment.service.RefundService;

@RestController
@RequestMapping("/api/payments")
@Tag(name = "Paiements", description = "Gestion des paiements et remboursements")
public class PaymentController {

    private final PaymentService paymentService;
    private final RefundService refundService;

    public PaymentController(PaymentService paymentService, RefundService refundService) {
        this.paymentService = paymentService;
        this.refundService = refundService;
    }

    /** Initiate a payment (201, 400, 409, 502). */
    @PostMapping
    @Operation(summary = "Initier un paiement (STUDENT, studentId pris dans le token JWT, montant lu depuis course-service)")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Paiement initié"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant ou compte désactivé"),
            @ApiResponse(responseCode = "404", description = "Cours, classe ou utilisateur introuvable"),
            @ApiResponse(responseCode = "409", description = "Non éligible au paiement ou paiement déjà existant"),
            @ApiResponse(responseCode = "503", description = "Service distant temporairement indisponible")
    })
    public ResponseEntity<PaymentResponse> initiate(@Valid @RequestBody InitiatePaymentRequest request,
                                                    @AuthenticationPrincipal AuthUser authUser) {
        String studentId = authUser != null ? authUser.userId() : request.studentId();
        if (studentId == null || studentId.isBlank()) {
            throw new BadRequestException("studentId is required");
        }
        InitiatePaymentRequest effectiveRequest = new InitiatePaymentRequest(
                studentId,
                request.studentName(),
                request.courseId(),
                request.courseTitle(),
                request.enrollmentId(),
                request.amount(),
                request.currency(),
                request.paymentMethod(),
                request.classId()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(paymentService.initiate(effectiveRequest));
    }

    /** List / history of payments, filters: ?status=SUCCESS&studentId=... (200). */
    @GetMapping
    @Operation(summary = "Rechercher et lister l'historique des paiements")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Page des paiements"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Compte désactivé")
    })
    public PageResponse<PaymentResponse> search(
            @RequestParam(name = "status", required = false) PaymentStatus status,
            @RequestParam(name = "studentId", required = false) String studentId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return paymentService.search(status, studentId, pageable);
    }

    /** Payment status (200, 404). */
    @GetMapping("/{id}/status")
    @Operation(summary = "Consulter le statut d'un paiement")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Statut du paiement"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Compte désactivé"),
            @ApiResponse(responseCode = "404", description = "Paiement introuvable")
    })
    public PaymentStatusResponse status(@PathVariable("id") Long id) {
        return paymentService.getStatus(id);
    }

    /** Full payment details (200, 404). */
    @GetMapping("/{id}")
    @Operation(summary = "Obtenir le détail complet d'un paiement")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Détail du paiement"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Compte désactivé"),
            @ApiResponse(responseCode = "404", description = "Paiement introuvable")
    })
    public PaymentResponse get(@PathVariable("id") Long id) {
        return paymentService.getPayment(id);
    }

    /** Refund, full or partial (200, 400, 404, 409, 502). */
    @PostMapping("/{id}/refund")
    @Operation(summary = "Rembourser un paiement (total ou partiel) – ADMIN")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Remboursement effectué"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Nécessite un token ADMIN ou compte désactivé"),
            @ApiResponse(responseCode = "404", description = "Paiement introuvable")
    })
    public RefundResponse refund(@PathVariable("id") Long id,
                                 @Valid @RequestBody RefundRequest request,
                                 @AuthenticationPrincipal AuthUser authUser) {
        String requestedBy = (request.requestedBy() != null && !request.requestedBy().isBlank())
                ? request.requestedBy()
                : (authUser != null ? authUser.userId() : "admin");
        RefundRequest effective = new RefundRequest(request.amount(), request.reason(), requestedBy);
        return refundService.refund(id, effective);
    }
}
