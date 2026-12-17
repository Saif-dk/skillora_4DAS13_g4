package com.elearning.complaint.controller;

import com.elearning.complaint.dto.IntegrationStatusResponse;
import com.elearning.complaint.entity.EventLog;
import com.elearning.complaint.security.AuthUser;
import com.elearning.complaint.service.EventLogService;
import com.elearning.complaint.service.UserDirectoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@Tag(name = "Intégration", description = "Supervision de l'intégration synchrone (Feign/Eureka) et asynchrone (RabbitMQ) (réservé ADMIN)")
@SecurityRequirement(name = "bearerAuth")
public class AdminIntegrationController {

    private final UserDirectoryService userDirectoryService;
    private final RabbitTemplate rabbitTemplate;
    private final DiscoveryClient discoveryClient;
    private final EventLogService eventLogService;

    public AdminIntegrationController(UserDirectoryService userDirectoryService,
                                      RabbitTemplate rabbitTemplate,
                                      DiscoveryClient discoveryClient,
                                      EventLogService eventLogService) {
        this.userDirectoryService = userDirectoryService;
        this.rabbitTemplate = rabbitTemplate;
        this.discoveryClient = discoveryClient;
        this.eventLogService = eventLogService;
    }

    @GetMapping("/integration/status")
    @Operation(
            summary = "Vérifier le statut d'intégration (user-service, RabbitMQ, Eureka) (ADMIN)",
            description = "Nécessite un token ADMIN. Effectue un appel Feign réel vers user-service, sonde RabbitMQ et compte les instances USER-SERVICE dans Eureka."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Statut d'intégration retourné"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant ou compte désactivé (nécessite un token ADMIN)")
    })
    public ResponseEntity<IntegrationStatusResponse> getIntegrationStatus(
            @Parameter(hidden = true) @AuthenticationPrincipal AuthUser authUser) {
        String userServiceStatus = userDirectoryService.checkUserServiceStatus(authUser.userId());
        String rabbitStatus = checkRabbitStatus();
        int instances = countUserServiceInstances();
        return ResponseEntity.ok(new IntegrationStatusResponse(userServiceStatus, rabbitStatus, instances));
    }

    @GetMapping("/complaints/events")
    @Operation(
            summary = "Consulter le journal des événements RabbitMQ (ADMIN)",
            description = "Nécessite un token ADMIN. Retourne le journal des événements publiés/reçus triés par date décroissante."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Journal des événements retourné"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant ou compte désactivé (nécessite un token ADMIN)")
    })
    public ResponseEntity<Page<EventLog>> getEvents(
            @Parameter(description = "Filtrer par direction (PUBLISHED ou RECEIVED)", example = "PUBLISHED")
            @RequestParam(required = false) String direction,
            @Parameter(description = "Filtrer par routing key", example = "complaint.created")
            @RequestParam(required = false) String routingKey,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(eventLogService.getEvents(direction, routingKey, page, size));
    }

    private String checkRabbitStatus() {
        try {
            Boolean open = rabbitTemplate.execute(channel -> channel != null && channel.isOpen());
            return Boolean.TRUE.equals(open) ? "UP" : "DOWN";
        } catch (Exception ex) {
            return "DOWN";
        }
    }

    private int countUserServiceInstances() {
        try {
            return discoveryClient.getInstances("USER-SERVICE").size();
        } catch (Exception ex) {
            return 0;
        }
    }
}
