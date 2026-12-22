package com.elearning.user.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "outbox_events")
@CompoundIndex(name = "idx_outbox_status_next", def = "{'status': 1, 'nextAttemptAt': 1}")
public class OutboxEvent {

    @Id
    private String id; // eventId (UUID)

    private String eventType;
    private String routingKey;
    private String payload; // raw JSON string
    private String correlationId;
    private String resourceId;
    private OutboxStatus status;
    private Instant createdAt;
    private Instant publishedAt;
    private Instant nextAttemptAt;
    private int attempts;
    private Instant lockedUntil;
    private String lastError; // max 1000 chars, no sensitive data
}
