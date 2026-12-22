package com.elearning.forum.event;

import com.elearning.forum.model.OutboxEvent;
import com.elearning.forum.model.OutboxStatus;
import com.elearning.forum.repository.OutboxEventRepository;
import com.elearning.forum.security.CorrelationIdFilter;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

@Service
public class ForumEventOutbox {

    private static final Logger log = LoggerFactory.getLogger(ForumEventOutbox.class);
    public static final String PRODUCER = "skillora-forum-service";
    public static final int EVENT_VERSION = 1;

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;
    private final boolean enabled;

    public ForumEventOutbox(
            OutboxEventRepository outboxEventRepository,
            ObjectMapper objectMapper,
            @Value("${app.events.enabled:true}") boolean enabled) {
        this.outboxEventRepository = outboxEventRepository;
        this.objectMapper = objectMapper;
        this.enabled = enabled;
    }

    public String enqueue(String eventType, String routingKey, Object data) {
        return enqueue(eventType, routingKey, data, CorrelationIdFilter.currentOrNew());
    }

    public String enqueue(String eventType, String routingKey, Object data, String correlationId) {
        if (!enabled) {
            log.debug("Event publication disabled; skipping {}", eventType);
            return null;
        }

        String eventId = UUID.randomUUID().toString();
        Instant now = Instant.now();
        ForumEventEnvelope<Object> envelope = new ForumEventEnvelope<>(
                eventId, eventType, EVENT_VERSION, now, PRODUCER, correlationId, data);
        try {
            String payload = objectMapper.writeValueAsString(envelope);
            OutboxEvent event = OutboxEvent.builder()
                    .id(eventId)
                    .eventType(eventType)
                    .routingKey(routingKey)
                    .payload(payload)
                    .correlationId(correlationId)
                    .status(OutboxStatus.PENDING)
                    .createdAt(now)
                    .nextAttemptAt(now)
                    .attempts(0)
                    .build();
            outboxEventRepository.save(event);
            log.info("Enqueued outbox event eventType={} eventId={} correlationId={}",
                    eventType, eventId, correlationId);
            return eventId;
        } catch (Exception ex) {
            log.error("Failed to enqueue outbox event eventType={} eventId={}: {}",
                    eventType, eventId, ex.getClass().getSimpleName());
            return null;
        }
    }

    /**
     * Use for lifecycle events whose durable outbox record is required before the
     * RabbitMQ listener can acknowledge the source event.
     */
    public String enqueueRequired(String eventType, String routingKey, Object data, String correlationId) {
        String eventId = enqueue(eventType, routingKey, data, correlationId);
        if (eventId == null) {
            throw new IllegalStateException(
                    "Could not persist required forum outbox event: " + eventType);
        }
        return eventId;
    }
}
