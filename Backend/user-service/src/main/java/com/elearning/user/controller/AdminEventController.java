package com.elearning.user.controller;

import com.elearning.user.dto.EventLogItemResponse;
import com.elearning.user.model.OutboxEvent;
import com.elearning.user.model.ProcessedEvent;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/user")
@Tag(name = "Admin - Événements", description = "Consultation du journal asynchrone RabbitMQ (réservé au rôle ADMIN)")
@SecurityRequirement(
        name = "keycloakOAuth2",
        scopes = {"openid", "profile", "email"}
)
public class AdminEventController {

    private static final int DEFAULT_LIMIT = 50;
    private static final int MAX_LIMIT = 100;

    private final MongoTemplate mongoTemplate;

    public AdminEventController(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @GetMapping("/events")
    @Operation(
            summary = "Lister les événements publiés et reçus par user-service",
            description = "Agrège les collections outbox_events (PUBLISHED) et processed_events (RECEIVED), triés par date décroissante, avec filtre optionnel sur status et limite maximale de 100."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des événements retournée"),
            @ApiResponse(responseCode = "401", description = "Token JWT manquant ou invalide"),
            @ApiResponse(responseCode = "403", description = "Accès refusé : rôle ADMIN requis")
    })
    public ResponseEntity<List<EventLogItemResponse>> getEvents(
            @Parameter(description = "Filtrer par statut (PENDING, PUBLISHED, FAILED, RECEIVED, IGNORED)", example = "PUBLISHED")
            @RequestParam(required = false) String status,
            @Parameter(description = "Nombre maximal de résultats (1 à 100)", example = "50")
            @RequestParam(required = false, defaultValue = "50") int limit) {
        int safeLimit = Math.max(1, Math.min(limit <= 0 ? DEFAULT_LIMIT : limit, MAX_LIMIT));
        String normalizedStatus = (status != null && !status.isBlank()) ? status.trim().toUpperCase() : null;

        Query outboxQuery = new Query().with(Sort.by(Sort.Direction.DESC, "createdAt")).limit(safeLimit);
        Query processedQuery = new Query().with(Sort.by(Sort.Direction.DESC, "processedAt")).limit(safeLimit);
        if (normalizedStatus != null) {
            outboxQuery.addCriteria(Criteria.where("status").is(normalizedStatus));
            processedQuery.addCriteria(Criteria.where("status").is(normalizedStatus));
        }

        List<EventLogItemResponse> items = new ArrayList<>();
        for (OutboxEvent event : mongoTemplate.find(outboxQuery, OutboxEvent.class)) {
            items.add(new EventLogItemResponse(
                    event.getId(),
                    event.getEventType(),
                    "PUBLISHED",
                    event.getStatus() != null ? event.getStatus().name() : "PENDING",
                    event.getCreatedAt()
            ));
        }
        for (ProcessedEvent event : mongoTemplate.find(processedQuery, ProcessedEvent.class)) {
            items.add(new EventLogItemResponse(
                    event.getEventId(),
                    event.getEventType(),
                    "RECEIVED",
                    event.getStatus() != null ? event.getStatus() : "RECEIVED",
                    event.getProcessedAt()
            ));
        }

        items.sort(Comparator.comparing(
                EventLogItemResponse::date,
                Comparator.nullsLast(Comparator.reverseOrder())
        ));
        if (items.size() > safeLimit) {
            return ResponseEntity.ok(items.subList(0, safeLimit));
        }
        return ResponseEntity.ok(items);
    }
}
