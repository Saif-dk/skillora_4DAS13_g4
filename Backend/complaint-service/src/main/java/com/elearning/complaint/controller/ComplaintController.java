package com.elearning.complaint.controller;

import com.elearning.complaint.dto.*;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/complaints")
@Tag(name = "Réclamations", description = "Gestion des réclamations et des réponses par les utilisateurs authentifiés")
@SecurityRequirement(name = "bearerAuth")
public class ComplaintController {

    private final ComplaintService complaintService;

    public ComplaintController(ComplaintService complaintService) {
        this.complaintService = complaintService;
    }

    @PostMapping
    @Operation(
            summary = "Créer une réclamation (STUDENT ou TEACHER)",
            description = "Soumet une nouvelle réclamation. Le requesterId est extrait du JWT, jamais du body. Statut initial : OPEN. Interdit aux ADMIN."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Réclamation créée avec succès"),
            @ApiResponse(responseCode = "400", description = "Données invalides ou UUID de catégorie mal formé"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Compte désactivé ou rôle insuffisant (interdit aux administrateurs ADMIN)"),
            @ApiResponse(responseCode = "404", description = "Catégorie ou utilisateur introuvable"),
            @ApiResponse(responseCode = "503", description = "Service utilisateur temporairement indisponible")
    })
    public ResponseEntity<ComplaintResponse> createComplaint(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "Données de la réclamation à créer",
                    required = true,
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "Nouvelle réclamation",
                                    value = """
                                            {
                                              "subject": "Problème de paiement",
                                              "description": "J'ai payé mais je n'ai pas accès au cours.",
                                              "categoryId": "11111111-2222-3333-4444-555555555555"
                                            }
                                            """
                            )
                    )
            )
            @Valid @RequestBody CreateComplaintRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal AuthUser authUser) {
        return ResponseEntity.status(HttpStatus.CREATED).body(complaintService.createComplaint(request, authUser));
    }

    @GetMapping
    @Operation(
            summary = "Lister les réclamations",
            description = "STUDENT/TEACHER : uniquement ses propres réclamations. ADMIN : toutes, avec filtre optionnel ?status=OPEN|IN_PROGRESS|ACCEPTED|REJECTED."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des réclamations retournée"),
            @ApiResponse(responseCode = "400", description = "Statut de filtre inconnu"),
            @ApiResponse(responseCode = "401", description = "Non authentifié")
    })
    public ResponseEntity<List<ComplaintResponse>> getComplaints(
            @Parameter(description = "Filtre optionnel par statut (OPEN, IN_PROGRESS, ACCEPTED, REJECTED)", example = "OPEN")
            @RequestParam(required = false) String status,
            @Parameter(hidden = true) @AuthenticationPrincipal AuthUser authUser) {
        return ResponseEntity.ok(complaintService.getComplaints(authUser, status));
    }

    @GetMapping("/{id}")
    @Operation(
            summary = "Obtenir une réclamation par ID (avec ses réponses)",
            description = "STUDENT/TEACHER : uniquement sa propre réclamation. ADMIN : toutes les réclamations."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Réclamation trouvée"),
            @ApiResponse(responseCode = "400", description = "ID invalide (UUID mal formé)"),
            @ApiResponse(responseCode = "401", description = "Non authentifié"),
            @ApiResponse(responseCode = "403", description = "Réclamation appartenant à un autre utilisateur"),
            @ApiResponse(responseCode = "404", description = "Réclamation introuvable")
    })
    public ResponseEntity<ComplaintResponse> getComplaintById(
            @Parameter(description = "UUID de la réclamation", example = "a1b2c3d4-e5f6-7890-abcd-ef1234567890")
            @PathVariable UUID id,
            @Parameter(hidden = true) @AuthenticationPrincipal AuthUser authUser) {
        return ResponseEntity.ok(complaintService.getComplaintById(id.toString(), authUser));
    }

    @PutMapping("/{id}")
    @Operation(
            summary = "Modifier une réclamation (propriétaire uniquement, statut OPEN)",
            description = "Permet au propriétaire de modifier le sujet, la description et la catégorie tant que le statut est OPEN. Interdit aux autres utilisateurs et aux ADMIN."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Réclamation modifiée avec succès"),
            @ApiResponse(responseCode = "400", description = "Données invalides ou UUID mal formé"),
            @ApiResponse(responseCode = "401", description = "Non authentifié"),
            @ApiResponse(responseCode = "403", description = "Accès refusé : seul le propriétaire peut modifier"),
            @ApiResponse(responseCode = "404", description = "Réclamation ou catégorie introuvable"),
            @ApiResponse(responseCode = "409", description = "Modification impossible : le statut n'est pas OPEN")
    })
    public ResponseEntity<ComplaintResponse> updateComplaint(
            @Parameter(description = "UUID de la réclamation", example = "a1b2c3d4-e5f6-7890-abcd-ef1234567890")
            @PathVariable UUID id,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "Nouvelles données de la réclamation",
                    required = true,
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "Modification de réclamation",
                                    value = """
                                            {
                                              "subject": "Problème de paiement",
                                              "description": "Le paiement a été débité deux fois sur ma carte.",
                                              "categoryId": "11111111-2222-3333-4444-555555555555"
                                            }
                                            """
                            )
                    )
            )
            @Valid @RequestBody UpdateComplaintRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal AuthUser authUser) {
        return ResponseEntity.ok(complaintService.updateComplaint(id.toString(), request, authUser));
    }

    @DeleteMapping("/{id}")
    @Operation(
            summary = "Supprimer une réclamation",
            description = "Le propriétaire peut supprimer sa réclamation uniquement si son statut est OPEN (les réponses associées sont supprimées). Un ADMIN peut supprimer n'importe quelle réclamation."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Réclamation supprimée avec succès"),
            @ApiResponse(responseCode = "400", description = "UUID mal formé"),
            @ApiResponse(responseCode = "401", description = "Non authentifié"),
            @ApiResponse(responseCode = "403", description = "Non autorisé"),
            @ApiResponse(responseCode = "404", description = "Réclamation introuvable"),
            @ApiResponse(responseCode = "409", description = "Suppression refusée pour le propriétaire : la réclamation n'est plus au statut OPEN")
    })
    public ResponseEntity<Void> deleteComplaint(
            @Parameter(description = "UUID de la réclamation", example = "a1b2c3d4-e5f6-7890-abcd-ef1234567890")
            @PathVariable UUID id,
            @Parameter(hidden = true) @AuthenticationPrincipal AuthUser authUser) {
        complaintService.deleteComplaint(id.toString(), authUser);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/replies")
    @Operation(
            summary = "Lister les réponses d'une réclamation",
            description = "Retourne les réponses associées à une réclamation, triées par date de création croissante. Accessible au propriétaire ou à un ADMIN."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des réponses retournée"),
            @ApiResponse(responseCode = "400", description = "UUID mal formé"),
            @ApiResponse(responseCode = "401", description = "Non authentifié"),
            @ApiResponse(responseCode = "403", description = "Accès refusé : propriétaire ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Réclamation introuvable")
    })
    public ResponseEntity<List<ReplyResponse>> getReplies(
            @Parameter(description = "UUID de la réclamation", example = "a1b2c3d4-e5f6-7890-abcd-ef1234567890")
            @PathVariable UUID id,
            @Parameter(hidden = true) @AuthenticationPrincipal AuthUser authUser) {
        return ResponseEntity.ok(complaintService.getReplies(id.toString(), authUser));
    }

    @PostMapping("/{id}/replies")
    @Operation(
            summary = "Ajouter une réponse à une réclamation",
            description = "Autorisé : propriétaire de la réclamation ou ADMIN. Si ADMIN répond et statut OPEN → passage automatique à IN_PROGRESS. Interdit si statut ACCEPTED ou REJECTED."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Réponse ajoutée avec succès"),
            @ApiResponse(responseCode = "400", description = "Contenu vide ou UUID mal formé"),
            @ApiResponse(responseCode = "401", description = "Non authentifié"),
            @ApiResponse(responseCode = "403", description = "Non autorisé"),
            @ApiResponse(responseCode = "404", description = "Réclamation introuvable"),
            @ApiResponse(responseCode = "409", description = "Réclamation déjà clôturée (ACCEPTED ou REJECTED)")
    })
    public ResponseEntity<ReplyResponse> addReply(
            @Parameter(description = "UUID de la réclamation", example = "a1b2c3d4-e5f6-7890-abcd-ef1234567890")
            @PathVariable UUID id,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "Contenu de la réponse",
                    required = true,
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "Réponse utilisateur",
                                    value = """
                                            {
                                              "content": "Merci de me répondre rapidement."
                                            }
                                            """
                            )
                    )
            )
            @Valid @RequestBody ReplyRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal AuthUser authUser) {
        return ResponseEntity.status(HttpStatus.CREATED).body(complaintService.addReply(id.toString(), request, authUser));
    }

    @PutMapping("/{id}/replies/{replyId}")
    @Operation(
            summary = "Modifier une réponse",
            description = "Permet uniquement à l'auteur de la réponse de modifier son contenu, tant que la réclamation n'est pas clôturée (ACCEPTED ou REJECTED)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Réponse modifiée avec succès"),
            @ApiResponse(responseCode = "400", description = "Contenu vide ou UUID mal formé"),
            @ApiResponse(responseCode = "401", description = "Non authentifié"),
            @ApiResponse(responseCode = "403", description = "Accès refusé : seul l'auteur peut modifier cette réponse"),
            @ApiResponse(responseCode = "404", description = "Réclamation ou réponse introuvable"),
            @ApiResponse(responseCode = "409", description = "Réclamation déjà clôturée (ACCEPTED ou REJECTED)")
    })
    public ResponseEntity<ReplyResponse> updateReply(
            @Parameter(description = "UUID de la réclamation", example = "a1b2c3d4-e5f6-7890-abcd-ef1234567890")
            @PathVariable UUID id,
            @Parameter(description = "UUID de la réponse", example = "f9e8d7c6-b5a4-3210-9876-543210fedcba")
            @PathVariable UUID replyId,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "Nouveau contenu de la réponse",
                    required = true,
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "Modification de réponse",
                                    value = """
                                            {
                                              "content": "Merci de me répondre rapidement, voici la référence #4821."
                                            }
                                            """
                            )
                    )
            )
            @Valid @RequestBody ReplyRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal AuthUser authUser) {
        return ResponseEntity.ok(complaintService.updateReply(id.toString(), replyId.toString(), request, authUser));
    }

    @DeleteMapping("/{id}/replies/{replyId}")
    @Operation(
            summary = "Supprimer une réponse",
            description = "Permet à l'auteur de la réponse ou à un ADMIN de supprimer une réponse."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Réponse supprimée avec succès"),
            @ApiResponse(responseCode = "400", description = "UUID mal formé"),
            @ApiResponse(responseCode = "401", description = "Non authentifié"),
            @ApiResponse(responseCode = "403", description = "Accès refusé : auteur ou ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Réclamation ou réponse introuvable")
    })
    public ResponseEntity<Void> deleteReply(
            @Parameter(description = "UUID de la réclamation", example = "a1b2c3d4-e5f6-7890-abcd-ef1234567890")
            @PathVariable UUID id,
            @Parameter(description = "UUID de la réponse", example = "f9e8d7c6-b5a4-3210-9876-543210fedcba")
            @PathVariable UUID replyId,
            @Parameter(hidden = true) @AuthenticationPrincipal AuthUser authUser) {
        complaintService.deleteReply(id.toString(), replyId.toString(), authUser);
        return ResponseEntity.noContent().build();
    }
}
