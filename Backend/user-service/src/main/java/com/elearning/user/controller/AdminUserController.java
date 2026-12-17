package com.elearning.user.controller;

import com.elearning.user.dto.AdminUpdateUserRequest;
import com.elearning.user.dto.UserResponse;
import com.elearning.user.service.AuthService;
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
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin")
@Tag(name = "Admin - Utilisateurs", description = "Endpoints d'administration des utilisateurs (réservés au rôle ADMIN)")
@SecurityRequirement(name = "bearerAuth")
public class AdminUserController {

    private final AuthService authService;

    public AdminUserController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/users")
    @Operation(
            summary = "Lister les utilisateurs avec filtres optionnels",
            description = "Retourne tous les utilisateurs de la plateforme, filtrables optionnellement par rôle (STUDENT, TEACHER, ADMIN), statut (ACTIVE, INACTIVE) et recherche textuelle (prénom, nom, email)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des utilisateurs retournée"),
            @ApiResponse(responseCode = "400", description = "Filtre role ou status invalide"),
            @ApiResponse(responseCode = "401", description = "Token JWT manquant ou invalide"),
            @ApiResponse(responseCode = "403", description = "Accès refusé : rôle ADMIN requis ou compte désactivé")
    })
    public ResponseEntity<List<UserResponse>> getAllUsers(
            @Parameter(description = "Filtrer par rôle (STUDENT, TEACHER, ADMIN)", example = "STUDENT")
            @RequestParam(required = false) String role,
            @Parameter(description = "Filtrer par statut (ACTIVE, INACTIVE)", example = "ACTIVE")
            @RequestParam(required = false) String status,
            @Parameter(description = "Recherche textuelle dans prénom, nom ou email", example = "etudiant1")
            @RequestParam(required = false) String q) {
        return ResponseEntity.ok(authService.getAllUsers(role, status, q));
    }

    @GetMapping("/users/{id}")
    @Operation(
            summary = "Obtenir un utilisateur par son identifiant",
            description = "Retourne les détails complets (hors mot de passe) d'un utilisateur ciblé par son ID MongoDB."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Utilisateur trouvé"),
            @ApiResponse(responseCode = "401", description = "Token JWT manquant ou invalide"),
            @ApiResponse(responseCode = "403", description = "Accès refusé : rôle ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Utilisateur introuvable")
    })
    public ResponseEntity<UserResponse> getUserById(
            @Parameter(description = "Identifiant MongoDB de l'utilisateur (24 caractères hexadécimaux)", example = "64f1a2b3c4d5e6f7a8b9c0d1")
            @PathVariable String id) {
        return ResponseEntity.ok(authService.getUserById(id));
    }

    @PutMapping("/users/{id}")
    @Operation(
            summary = "Modifier un utilisateur (ADMIN)",
            description = "Permet à un administrateur de modifier le prénom, le nom et le rôle (STUDENT ou TEACHER) d'un utilisateur non-ADMIN."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Utilisateur mis à jour"),
            @ApiResponse(responseCode = "400", description = "Données invalides ou tentative de modification d'un compte ADMIN"),
            @ApiResponse(responseCode = "401", description = "Token JWT manquant ou invalide"),
            @ApiResponse(responseCode = "403", description = "Accès refusé : rôle ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Utilisateur introuvable")
    })
    public ResponseEntity<UserResponse> updateUser(
            @Parameter(description = "Identifiant MongoDB de l'utilisateur (24 caractères hexadécimaux)", example = "64f1a2b3c4d5e6f7a8b9c0d1")
            @PathVariable String id,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "Nouvelles informations de l'utilisateur",
                    required = true,
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "Passage en TEACHER",
                                    value = """
                                            {
                                              "firstName": "Yassine",
                                              "lastName": "Ben Ali",
                                              "role": "TEACHER"
                                            }
                                            """
                            )
                    )
            )
            @Valid @RequestBody AdminUpdateUserRequest request) {
        return ResponseEntity.ok(authService.adminUpdateUser(id, request));
    }

    @PatchMapping("/users/{id}/activate")
    @Operation(
            summary = "Activer un compte utilisateur",
            description = "Passe le statut du compte de INACTIVE à ACTIVE."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Compte activé avec succès"),
            @ApiResponse(responseCode = "401", description = "Token JWT manquant ou invalide"),
            @ApiResponse(responseCode = "403", description = "Accès refusé : rôle ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Utilisateur introuvable"),
            @ApiResponse(responseCode = "409", description = "Le compte est déjà actif")
    })
    public ResponseEntity<UserResponse> activateUser(
            @Parameter(description = "Identifiant MongoDB de l'utilisateur (24 caractères hexadécimaux)", example = "64f1a2b3c4d5e6f7a8b9c0d1")
            @PathVariable String id,
            Authentication authentication) {
        String currentAdminId = authentication != null ? (String) authentication.getPrincipal() : null;
        return ResponseEntity.ok(authService.activateUser(id, currentAdminId));
    }

    @PatchMapping("/users/{id}/deactivate")
    @Operation(
            summary = "Désactiver un compte utilisateur",
            description = "Passe le statut du compte à INACTIVE. Un administrateur ne peut pas se désactiver lui-même ni désactiver un autre ADMIN."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Compte désactivé avec succès"),
            @ApiResponse(responseCode = "400", description = "Auto-désactivation ou désactivation d'un ADMIN interdite"),
            @ApiResponse(responseCode = "401", description = "Token JWT manquant ou invalide"),
            @ApiResponse(responseCode = "403", description = "Accès refusé : rôle ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Utilisateur introuvable"),
            @ApiResponse(responseCode = "409", description = "Le compte est déjà inactif")
    })
    public ResponseEntity<UserResponse> deactivateUser(
            @Parameter(description = "Identifiant MongoDB de l'utilisateur (24 caractères hexadécimaux)", example = "64f1a2b3c4d5e6f7a8b9c0d1")
            @PathVariable String id,
            Authentication authentication) {
        String currentAdminId = (String) authentication.getPrincipal();
        return ResponseEntity.ok(authService.deactivateUser(id, currentAdminId));
    }

    @DeleteMapping("/users/{id}")
    @Operation(
            summary = "Supprimer un compte utilisateur",
            description = "Supprime définitivement un compte utilisateur. Un administrateur ne peut pas supprimer son propre compte ni un autre compte ADMIN."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Utilisateur supprimé avec succès"),
            @ApiResponse(responseCode = "400", description = "Auto-suppression ou suppression d'un ADMIN interdite"),
            @ApiResponse(responseCode = "401", description = "Token JWT manquant ou invalide"),
            @ApiResponse(responseCode = "403", description = "Accès refusé : rôle ADMIN requis"),
            @ApiResponse(responseCode = "404", description = "Utilisateur introuvable")
    })
    public ResponseEntity<Void> deleteUser(
            @Parameter(description = "Identifiant MongoDB de l'utilisateur (24 caractères hexadécimaux)", example = "64f1a2b3c4d5e6f7a8b9c0d1")
            @PathVariable String id,
            Authentication authentication) {
        String currentAdminId = (String) authentication.getPrincipal();
        authService.adminDeleteUser(id, currentAdminId);
        return ResponseEntity.noContent().build();
    }
}
