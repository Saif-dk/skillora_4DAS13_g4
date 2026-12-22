package com.elearning.complaint.controller;

import com.elearning.complaint.dto.ComplaintResponse;
import com.elearning.complaint.dto.ComplaintStatsResponse;
import com.elearning.complaint.dto.UpdateStatusRequest;
import com.elearning.complaint.security.AuthUser;
import com.elearning.complaint.service.ComplaintService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/complaints")
@Tag(name = "Admin - Réclamations", description = "Gestion administrative des réclamations (réservé au rôle ADMIN)")
@SecurityRequirement(name = "bearerAuth")
public class AdminComplaintController {

    private final ComplaintService complaintService;

    public AdminComplaintController(ComplaintService complaintService) {
        this.complaintService = complaintService;
    }

    @GetMapping
    @Operation(
            summary = "Lister toutes les réclamations avec filtres (ADMIN)",
            description = "Retourne toutes les réclamations de la plateforme, filtrables optionnellement par statut, catégorie (UUID) et mot-clé dans le sujet."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des réclamations retournée"),
            @ApiResponse(responseCode = "400", description = "Filtre status ou categoryId invalide"),
            @ApiResponse(responseCode = "401", description = "Non authentifié"),
            @ApiResponse(responseCode = "403", description = "Réservé aux administrateurs (ADMIN)")
    })
    public ResponseEntity<List<ComplaintResponse>> getAllComplaints(
            @Parameter(description = "Filtrer par statut (OPEN, IN_PROGRESS, ACCEPTED, REJECTED)", example = "OPEN")
            @RequestParam(required = false) String status,
            @Parameter(description = "Filtrer par UUID de catégorie", example = "11111111-2222-3333-4444-555555555555")
            @RequestParam(required = false) UUID categoryId,
            @Parameter(description = "Recherche textuelle dans le sujet", example = "paiement")
            @RequestParam(required = false) String q) {
        return ResponseEntity.ok(complaintService.getAdminComplaints(status, categoryId, q));
    }

    @GetMapping("/stats")
    @Operation(
            summary = "Obtenir les statistiques globales des réclamations (ADMIN)",
            description = "Retourne le nombre total de réclamations ainsi que la répartition par statut et par catégorie."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Statistiques retournées avec succès"),
            @ApiResponse(responseCode = "401", description = "Non authentifié"),
            @ApiResponse(responseCode = "403", description = "Réservé aux administrateurs (ADMIN)")
    })
    public ResponseEntity<ComplaintStatsResponse> getStats() {
        return ResponseEntity.ok(complaintService.getStats());
    }

    @PatchMapping("/{id}/assign")
    @Operation(
            summary = "S'assigner une réclamation (ADMIN)",
            description = "Assigne la réclamation à l'administrateur connecté (assignedAdminId extrait du token JWT). Impossible si la réclamation est déjà clôturée."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Réclamation assignée avec succès"),
            @ApiResponse(responseCode = "400", description = "UUID mal formé"),
            @ApiResponse(responseCode = "401", description = "Non authentifié"),
            @ApiResponse(responseCode = "403", description = "Réservé aux administrateurs (ADMIN)"),
            @ApiResponse(responseCode = "404", description = "Réclamation introuvable"),
            @ApiResponse(responseCode = "409", description = "Réclamation déjà clôturée (ACCEPTED ou REJECTED)")
    })
    public ResponseEntity<ComplaintResponse> assignComplaint(
            @Parameter(description = "UUID de la réclamation", example = "a1b2c3d4-e5f6-7890-abcd-ef1234567890")
            @PathVariable UUID id,
            @Parameter(hidden = true) @AuthenticationPrincipal AuthUser authUser) {
        return ResponseEntity.ok(complaintService.assignComplaint(id.toString(), authUser));
    }

    @PatchMapping("/{id}/status")
    @Operation(
            summary = "Mettre à jour le statut d'une réclamation (ADMIN)",
            description = "Permet à un administrateur de changer le statut : IN_PROGRESS, ACCEPTED ou REJECTED. OPEN est interdit. Impossible si déjà ACCEPTED ou REJECTED."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Statut mis à jour avec succès"),
            @ApiResponse(responseCode = "400", description = "Statut invalide (y compris OPEN) ou UUID mal formé"),
            @ApiResponse(responseCode = "401", description = "Non authentifié"),
            @ApiResponse(responseCode = "403", description = "Réservé aux administrateurs (ADMIN)"),
            @ApiResponse(responseCode = "404", description = "Réclamation introuvable"),
            @ApiResponse(responseCode = "409", description = "Réclamation déjà clôturée (ACCEPTED ou REJECTED)")
    })
    public ResponseEntity<ComplaintResponse> updateStatus(
            @Parameter(description = "UUID de la réclamation", example = "a1b2c3d4-e5f6-7890-abcd-ef1234567890")
            @PathVariable UUID id,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "Nouveau statut cible",
                    required = true,
                    content = @Content(
                            mediaType = "application/json",
                            examples = {
                                    @ExampleObject(
                                            name = "Accepter",
                                            value = """
                                                    {
                                                      "status": "ACCEPTED"
                                                    }
                                                    """
                                    ),
                                    @ExampleObject(
                                            name = "Rejeter",
                                            value = """
                                                    {
                                                      "status": "REJECTED"
                                                    }
                                                    """
                                    )
                            }
                    )
            )
            @Valid @RequestBody UpdateStatusRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal AuthUser authUser) {
        return ResponseEntity.ok(complaintService.updateStatus(id.toString(), request, authUser));
    }
}
