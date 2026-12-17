package com.elearning.forum.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.UUID;

@Document(collection = "event_log")
@Data
@NoArgsConstructor
public class EventLog {

    @Id
    private String id;

    private String eventId;

    private String routingKey;

    private String direction;

    private String status;

    private String payload;

    private Instant occurredAt;

    private Instant processedAt;

    public static EventLog of(String eventId, String routingKey, String direction,
                              String status, String payload, Instant occurredAt) {
        EventLog entry = new EventLog();
        entry.setId(UUID.randomUUID().toString());
        entry.setEventId(eventId);
        entry.setRoutingKey(routingKey);
        entry.setDirection(direction);
        entry.setStatus(status);
        entry.setPayload(payload);
        entry.setOccurredAt(occurredAt);
        entry.setProcessedAt(Instant.now());
        return entry;
    }
}
