package com.elearning.user.event;

import com.elearning.user.model.OutboxEvent;
import com.elearning.user.model.OutboxStatus;
import com.elearning.user.repository.OutboxEventRepository;
import com.elearning.user.security.CorrelationIdFilter;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

@Service
public class UserEventOutbox {

    private static final Logger log = LoggerFactory.getLogger(UserEventOutbox.class);
    public static final String PRODUCER = "user-service";
    public static final int EVENT_VERSION = 1;

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;
    private final boolean enabled;

    public UserEventOutbox(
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
        UserEventEnvelope<Object> envelope = new UserEventEnvelope<>(
                eventId,
                eventType,
                EVENT_VERSION,
                now,
                PRODUCER,
                correlationId,
                data
        );

        try {
            // MongoDB standalone (no replica set): written immediately after business persistence.
            // No @Transactional is used here so standalone MongoDB continues to work reliably.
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
            log.info("Enqueued outbox event eventType={} eventId={} correlationId={}", eventType, eventId, correlationId);
            return eventId;
        } catch (Exception ex) {
            log.error("Failed to enqueue outbox event eventType={} eventId={}: {}",
                    eventType, eventId, ex.getClass().getSimpleName());
            return null;
        }
    }

    public String enqueueRequired(String eventType, String routingKey, Object data) {
        return enqueueRequired(eventType, routingKey, data, null);
    }

    public String enqueueRequired(String eventType, String routingKey, Object data, String resourceId) {
        if (!enabled) {
            throw new IllegalStateException("Event publication is disabled; deletion cannot be requested");
        }
        String eventId = UUID.randomUUID().toString();
        Instant now = Instant.now();
        UserEventEnvelope<Object> envelope = new UserEventEnvelope<>(
                eventId,
                eventType,
                EVENT_VERSION,
                now,
                PRODUCER,
                CorrelationIdFilter.currentOrNew(),
                data
        );
        try {
            String payload = objectMapper.writeValueAsString(envelope);
            OutboxEvent event = OutboxEvent.builder()
                    .id(eventId)
                    .eventType(eventType)
                    .routingKey(routingKey)
                    .payload(payload)
                    .correlationId(CorrelationIdFilter.currentOrNew())
                    .resourceId(resourceId)
                    .status(OutboxStatus.PENDING)
                    .createdAt(now)
                    .nextAttemptAt(now)
                    .attempts(0)
                    .build();
            outboxEventRepository.save(event);
            return eventId;
        } catch (Exception ex) {
            log.error("Failed to persist required deletion outbox event eventType={} eventId={}",
                    eventType, eventId, ex);
            throw new IllegalStateException("Could not persist account deletion request", ex);
        }
    }
}
