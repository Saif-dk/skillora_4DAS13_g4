package com.elearning.user.controller;

import com.elearning.user.dto.PublicUserDto;
import com.elearning.user.dto.UserSummaryDto;
import com.elearning.user.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
@Tag(name = "Utilisateurs", description = "Consultation des utilisateurs (dont appels inter-services)")
@SecurityRequirement(name = "bearerAuth")
public class UserSummaryController {

    private final AuthService authService;

    public UserSummaryController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/{id}/summary")
    @Operation(
            summary = "Résumé d'un utilisateur (utilisé par complaint-service via OpenFeign)",
            description = "Retourne id, fullName, email, role et status (jamais le mot de passe). Accessible à ADMIN ou à l'utilisateur lui-même."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Résumé utilisateur retourné"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant ou compte désactivé"),
            @ApiResponse(responseCode = "404", description = "Utilisateur introuvable")
    })
    public ResponseEntity<UserSummaryDto> getUserSummary(
            @Parameter(description = "Identifiant MongoDB de l'utilisateur", example = "64f1a2b3c4d5e6f7a8b9c0d1")
            @PathVariable String id,
            Authentication authentication) {
        String requesterId = (String) authentication.getPrincipal();
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        return ResponseEntity.ok(authService.getUserSummary(id, requesterId, isAdmin));
    }

    @GetMapping("/{id}/public")
    @Operation(
            summary = "Profil public d'un utilisateur (tout rôle authentifié)",
            description = "Retourne id, displayName (Prénom N.) et role. N'expose jamais l'email ni le statut."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Profil public retourné"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "404", description = "Utilisateur introuvable")
    })
    public ResponseEntity<PublicUserDto> getPublicUser(
            @Parameter(description = "Identifiant MongoDB de l'utilisateur", example = "64f1a2b3c4d5e6f7a8b9c0d1")
            @PathVariable String id) {
        return ResponseEntity.ok(authService.getPublicProfile(id));
    }
}
