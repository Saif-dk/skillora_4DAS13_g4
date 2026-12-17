package com.elearning.user.controller;

import com.elearning.user.dto.NotificationResponse;
import com.elearning.user.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/users/me/notifications")
@Tag(name = "Notifications", description = "Consultation et lecture des notifications asynchrones de l'utilisateur")
@SecurityRequirement(name = "bearerAuth")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    @Operation(
            summary = "Lister mes notifications",
            description = "Retourne les notifications de l'utilisateur connecté, triées de la plus récente à la plus ancienne."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des notifications retournée"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant ou compte désactivé")
    })
    public ResponseEntity<List<NotificationResponse>> getMyNotifications(
            @Parameter(description = "Filtrer uniquement les notifications non lues", example = "false")
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            Authentication authentication) {
        String userId = (String) authentication.getPrincipal();
        return ResponseEntity.ok(notificationService.getMyNotifications(userId, unreadOnly));
    }

    @PatchMapping("/{id}/read")
    @Operation(
            summary = "Marquer une notification comme lue",
            description = "Passe le champ read à true si la notification appartient à l'utilisateur connecté."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Notification marquée comme lue"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Notification appartenant à un autre utilisateur ou compte désactivé"),
            @ApiResponse(responseCode = "404", description = "Notification introuvable")
    })
    public ResponseEntity<NotificationResponse> markAsRead(
            @Parameter(description = "Identifiant de la notification")
            @PathVariable String id,
            Authentication authentication) {
        String userId = (String) authentication.getPrincipal();
        return ResponseEntity.ok(notificationService.markAsRead(id, userId));
    }
}
