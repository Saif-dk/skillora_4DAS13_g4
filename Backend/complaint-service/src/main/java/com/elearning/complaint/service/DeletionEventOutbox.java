package com.elearning.complaint.service;

import com.elearning.complaint.config.RabbitMQConfig;
import com.elearning.complaint.dto.UserDeletionRequestedEvent;
import com.elearning.complaint.entity.OutboxEvent;
import com.elearning.complaint.repository.OutboxEventRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class DeletionEventOutbox {

    private final OutboxEventRepository outboxRepository;
    private final ObjectMapper objectMapper;

    public DeletionEventOutbox(OutboxEventRepository outboxRepository, ObjectMapper objectMapper) {
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
    }

    /**
     * Uses a deterministic event ID so retrying the same deletion request cannot
     * create multiple completion records. The outbox row is saved in the caller's
     * JPA transaction together with the anonymization and processed-event marker.
     */
    @Transactional
    public void enqueueCompletion(UserDeletionRequestedEvent sourceEvent) {
        String deletionRequestId = sourceEvent.data().deletionRequestId();
        String completionEventId = UUID.nameUUIDFromBytes(
                ("complaint:" + deletionRequestId).getBytes(StandardCharsets.UTF_8)).toString();

        if (outboxRepository.existsById(completionEventId)) {
            return;
        }

        Instant now = Instant.now();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("userId", sourceEvent.data().userId());
        data.put("deletionRequestId", deletionRequestId);
        data.put("serviceName", "complaint");

        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("eventId", completionEventId);
        envelope.put("eventType", "UserDeletionCompleted");
        envelope.put("eventVersion", 1);
        envelope.put("occurredAt", now.toString());
        envelope.put("producer", "skillora-complaint-service");
        envelope.put("correlationId", sourceEvent.correlationId() == null
                || sourceEvent.correlationId().isBlank() ? completionEventId : sourceEvent.correlationId());
        envelope.put("data", data);

        try {
            OutboxEvent outbox = new OutboxEvent();
            outbox.setId(completionEventId);
            outbox.setEventType("UserDeletionCompleted");
            outbox.setRoutingKey(RabbitMQConfig.USER_DELETION_COMPLETED_ROUTING_KEY);
            outbox.setPayload(objectMapper.writeValueAsString(envelope));
            outbox.setCorrelationId((String) envelope.get("correlationId"));
            outbox.setCreatedAt(now);
            outbox.setNextAttemptAt(now);
            outbox.setAttempts(0);
            outboxRepository.save(outbox);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize Complaint deletion completion", exception);
        }
    }
}
