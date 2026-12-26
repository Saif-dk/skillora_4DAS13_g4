package com.elearning.user.controller;

import com.elearning.user.dto.ChangePasswordRequest;
import com.elearning.user.dto.DeletionResponse;
import com.elearning.user.dto.MessageResponse;
import com.elearning.user.dto.UpdateProfileRequest;
import com.elearning.user.dto.UserResponse;
import com.elearning.user.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
@Tag(name = "Profil", description = "Gestion du profil de l'utilisateur authentifié")
@SecurityRequirement(
        name = "keycloakOAuth2",
        scopes = {"openid", "profile", "email"}
)
public class UserController {

    private final AuthService authService;

    public UserController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/me")
    @Operation(
            summary = "Obtenir le profil de l'utilisateur connecté",
            description = "Retourne les informations du compte correspondant à l'identifiant extrait du token JWT."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Profil retourné avec succès"),
            @ApiResponse(responseCode = "401", description = "Token JWT manquant ou invalide"),
            @ApiResponse(responseCode = "403", description = "Compte désactivé"),
            @ApiResponse(responseCode = "404", description = "Utilisateur introuvable")
    })
    public ResponseEntity<UserResponse> getMe(Authentication authentication) {
        String userId = (String) authentication.getPrincipal();
        return ResponseEntity.ok(authService.getUserById(userId));
    }

    @PutMapping("/me")
    @Operation(
            summary = "Modifier son profil personnel",
            description = "Met à jour uniquement le prénom et le nom de l'utilisateur connecté. L'email et le rôle ne sont pas modifiables."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Profil mis à jour avec succès"),
            @ApiResponse(responseCode = "400", description = "Données invalides (prénom ou nom manquant)"),
            @ApiResponse(responseCode = "401", description = "Token JWT manquant ou invalide"),
            @ApiResponse(responseCode = "403", description = "Compte désactivé")
    })
    public ResponseEntity<UserResponse> updateMe(
            Authentication authentication,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "Nouvelles informations du profil",
                    required = true,
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "Modification du profil",
                                    value = """
                                            {
                                              "firstName": "Yassine",
                                              "lastName": "Trabelsi"
                                            }
                                            """
                            )
                    )
            )
            @Valid @RequestBody UpdateProfileRequest request) {
        String userId = (String) authentication.getPrincipal();
        return ResponseEntity.ok(authService.updateProfile(userId, request));
    }

    @PutMapping("/me/password")
    @Operation(
            summary = "Changer son mot de passe",
            description = "Vérifie l'ancien mot de passe puis enregistre le nouveau mot de passe (8 caractères minimum)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Mot de passe modifié avec succès"),
            @ApiResponse(responseCode = "400", description = "Validation échouée ou ancien mot de passe incorrect"),
            @ApiResponse(responseCode = "401", description = "Token JWT manquant ou invalide"),
            @ApiResponse(responseCode = "403", description = "Compte désactivé")
    })
    public ResponseEntity<MessageResponse> changePassword(
            Authentication authentication,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "Ancien et nouveau mot de passe",
                    required = true,
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "Changement de mot de passe",
                                    value = """
                                            {
                                              "currentPassword": "Test1234!",
                                              "newPassword": "NewTest1234!"
                                            }
                                            """
                            )
                    )
            )
            @Valid @RequestBody ChangePasswordRequest request) {
        String userId = (String) authentication.getPrincipal();
        return ResponseEntity.ok(authService.changePassword(userId, request));
    }

    @DeleteMapping("/me")
    @Operation(
            summary = "Demander la suppression asynchrone de son propre compte",
            description = "Passe immédiatement le compte en DELETION_PENDING et lance le nettoyage inter-services. Interdit pour les comptes ADMIN."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "202", description = "Demande de suppression acceptée"),
            @ApiResponse(responseCode = "401", description = "Token JWT manquant ou invalide"),
            @ApiResponse(responseCode = "403", description = "Interdit pour un compte ADMIN ou compte désactivé")
    })
    public ResponseEntity<DeletionResponse> deleteMe(Authentication authentication) {
        String userId = (String) authentication.getPrincipal();
        return ResponseEntity.accepted().body(authService.deleteOwnAccount(userId));
    }
}
