package com.elearning.complaint.controller;

import com.elearning.complaint.dto.CategoryRequest;
import com.elearning.complaint.dto.CategoryResponse;
import com.elearning.complaint.dto.StatusResponse;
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
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Référentiels", description = "Catégories (CRUD ADMIN, lecture authentifiée) et statuts des réclamations (lecture seule)")
@SecurityRequirement(name = "bearerAuth")
public class ReferenceController {

    private final ComplaintService complaintService;

    public ReferenceController(ComplaintService complaintService) {
        this.complaintService = complaintService;
    }

    @GetMapping("/complaint-categories")
    @Operation(
            summary = "Lister toutes les catégories de réclamations",
            description = "Retourne la liste de toutes les catégories disponibles. Accessible à tout utilisateur authentifié."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des catégories retournée"),
            @ApiResponse(responseCode = "401", description = "Non authentifié")
    })
    public ResponseEntity<List<CategoryResponse>> getCategories() {
        return ResponseEntity.ok(complaintService.getAllCategories());
    }

    @PostMapping("/complaint-categories")
    @Operation(
            summary = "Créer une catégorie de réclamation (ADMIN)",
            description = "Ajoute une nouvelle catégorie de réclamation. Le nom doit être unique (insensible à la casse)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Catégorie créée avec succès"),
            @ApiResponse(responseCode = "400", description = "Nom invalide ou vide"),
            @ApiResponse(responseCode = "401", description = "Non authentifié"),
            @ApiResponse(responseCode = "403", description = "Réservé aux administrateurs (ADMIN)"),
            @ApiResponse(responseCode = "409", description = "Une catégorie avec ce nom existe déjà")
    })
    public ResponseEntity<CategoryResponse> createCategory(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "Nom de la nouvelle catégorie",
                    required = true,
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "Nouvelle catégorie",
                                    value = """
                                            {
                                              "name": "FACTURATION"
                                            }
                                            """
                            )
                    )
            )
            @Valid @RequestBody CategoryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(complaintService.createCategory(request));
    }

    @PutMapping("/complaint-categories/{id}")
    @Operation(
            summary = "Modifier une catégorie de réclamation (ADMIN)",
            description = "Met à jour le nom d'une catégorie existante. Le nom reste unique (insensible à la casse)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Catégorie modifiée avec succès"),
            @ApiResponse(responseCode = "400", description = "Nom invalide ou UUID mal formé"),
            @ApiResponse(responseCode = "401", description = "Non authentifié"),
            @ApiResponse(responseCode = "403", description = "Réservé aux administrateurs (ADMIN)"),
            @ApiResponse(responseCode = "404", description = "Catégorie introuvable"),
            @ApiResponse(responseCode = "409", description = "Une autre catégorie avec ce nom existe déjà")
    })
    public ResponseEntity<CategoryResponse> updateCategory(
            @Parameter(description = "UUID de la catégorie", example = "11111111-2222-3333-4444-555555555555")
            @PathVariable UUID id,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "Nouveau nom de la catégorie",
                    required = true,
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "Renommage catégorie",
                                    value = """
                                            {
                                              "name": "FACTURATION_AVANCEE"
                                            }
                                            """
                            )
                    )
            )
            @Valid @RequestBody CategoryRequest request) {
        return ResponseEntity.ok(complaintService.updateCategory(id.toString(), request));
    }

    @DeleteMapping("/complaint-categories/{id}")
    @Operation(
            summary = "Supprimer une catégorie de réclamation (ADMIN)",
            description = "Supprime une catégorie si elle n'est utilisée par aucune réclamation."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Catégorie supprimée avec succès"),
            @ApiResponse(responseCode = "400", description = "UUID mal formé"),
            @ApiResponse(responseCode = "401", description = "Non authentifié"),
            @ApiResponse(responseCode = "403", description = "Réservé aux administrateurs (ADMIN)"),
            @ApiResponse(responseCode = "404", description = "Catégorie introuvable"),
            @ApiResponse(responseCode = "409", description = "Catégorie utilisée par une ou plusieurs réclamations")
    })
    public ResponseEntity<Void> deleteCategory(
            @Parameter(description = "UUID de la catégorie", example = "11111111-2222-3333-4444-555555555555")
            @PathVariable UUID id) {
        complaintService.deleteCategory(id.toString());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/complaint-statuses")
    @Operation(
            summary = "Lister tous les statuts de réclamations",
            description = "Retourne la liste en lecture seule de tous les statuts du workflow (OPEN, IN_PROGRESS, ACCEPTED, REJECTED). Nécessite un JWT valide."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des statuts retournée"),
            @ApiResponse(responseCode = "401", description = "Non authentifié")
    })
    public ResponseEntity<List<StatusResponse>> getStatuses() {
        return ResponseEntity.ok(complaintService.getAllStatuses());
    }
}
