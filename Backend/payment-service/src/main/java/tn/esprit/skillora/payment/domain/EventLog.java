package tn.esprit.skillora.payment.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "event_log")
public class EventLog {

    @Id
    @Column(length = 36, nullable = false)
    private String id;

    @Column(name = "event_id", nullable = false, length = 100)
    private String eventId;

    @Column(name = "routing_key", nullable = false, length = 100)
    private String routingKey;

    @Column(nullable = false, length = 20)
    private String direction;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "payload")
    private String payload;

    @Column(name = "occurred_at")
    private Instant occurredAt;

    @Column(name = "processed_at")
    private Instant processedAt;

    public EventLog() {
    }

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

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }

    public String getRoutingKey() { return routingKey; }
    public void setRoutingKey(String routingKey) { this.routingKey = routingKey; }

    public String getDirection() { return direction; }
    public void setDirection(String direction) { this.direction = direction; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getPayload() { return payload; }
    public void setPayload(String payload) { this.payload = payload; }

    public Instant getOccurredAt() { return occurredAt; }
    public void setOccurredAt(Instant occurredAt) { this.occurredAt = occurredAt; }

    public Instant getProcessedAt() { return processedAt; }
    public void setProcessedAt(Instant processedAt) { this.processedAt = processedAt; }
}
