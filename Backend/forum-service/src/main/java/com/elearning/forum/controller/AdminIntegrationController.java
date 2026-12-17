package com.elearning.forum.controller;

import com.elearning.forum.dto.PageResponse;
import com.elearning.forum.model.EventLog;
import com.elearning.forum.service.EventLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/forum")
@RequiredArgsConstructor
@Tag(name = "Intégration", description = "Journal des événements RabbitMQ et supervision d'intégration")
public class AdminIntegrationController {

    private final EventLogService eventLogService;

    @GetMapping("/events")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(
            summary = "Journal des événements RabbitMQ",
            description = "Nécessite un token ADMIN. Liste les événements publiés et reçus avec filtres direction/routingKey."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Page d'événements retournée"),
            @ApiResponse(responseCode = "401", description = "Token absent, invalide ou expiré : faire Authorize"),
            @ApiResponse(responseCode = "403", description = "Rôle insuffisant ou compte désactivé")
    })
    public PageResponse<EventLog> listEvents(
            @RequestParam(required = false) String direction,
            @RequestParam(required = false) String routingKey,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Page<EventLog> result = eventLogService.list(direction, routingKey, page, size);
        return new PageResponse<>(
                result.getContent(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }
}
