package tn.esprit.classe.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.classe.model.EventLog;
import tn.esprit.classe.service.EventLogService;

@RestController
@RequestMapping("/api/v1/admin/classes")
@Tag(name = "Intégration", description = "Journal des événements RabbitMQ (réservé ADMIN)")
@SecurityRequirement(name = "bearerAuth")
public class AdminIntegrationController {

    private final EventLogService eventLogService;

    public AdminIntegrationController(EventLogService eventLogService) {
        this.eventLogService = eventLogService;
    }

    @GetMapping("/events")
    @Operation(
            summary = "Consulter le journal des événements RabbitMQ (ADMIN)",
            description = "Nécessite un token ADMIN."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Journal des événements retourné"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Compte désactivé ou rôle insuffisant")
    })
    public ResponseEntity<Page<EventLog>> getEvents(
            @RequestParam(required = false) String direction,
            @RequestParam(required = false) String routingKey,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(eventLogService.getEvents(direction, routingKey, page, size));
    }
}
