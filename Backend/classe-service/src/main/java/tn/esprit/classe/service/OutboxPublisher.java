package tn.esprit.classe.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tn.esprit.classe.config.RabbitMQConfig;
import tn.esprit.classe.dto.EventEnvelope;
import tn.esprit.classe.model.OutboxEvent;
import tn.esprit.classe.repository.OutboxEventRepository;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
    private static final String PRODUCER = "skillora-classroom-service";

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    public void publishEnrollmentActivated(String enrollmentId, Long classId, String courseId, String studentId, String correlationId) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("enrollmentId", enrollmentId);
        data.put("classId", classId);
        data.put("courseId", courseId);
        data.put("studentId", studentId);
        enqueue("EnrollmentActivated", 1, RabbitMQConfig.RK_ENROLLMENT_ACTIVATED, data, correlationId);
    }

    public void publishEnrollmentCancelled(String enrollmentId, Long classId, String studentId, String reason, String correlationId) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("enrollmentId", enrollmentId);
        data.put("classId", classId);
        data.put("studentId", studentId);
        data.put("reason", reason);
        enqueue("EnrollmentCancelled", 1, RabbitMQConfig.RK_ENROLLMENT_CANCELLED, data, correlationId);
    }

    public void publishEnrollmentActivationFailed(String paymentId, String enrollmentId, String reason, String correlationId) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("paymentId", paymentId);
        data.put("enrollmentId", enrollmentId);
        data.put("reason", reason);
        enqueue("EnrollmentActivationFailed", 1, RabbitMQConfig.RK_ENROLLMENT_ACTIVATION_FAILED, data, correlationId);
    }

    private void enqueue(String eventType, int version, String routingKey, Map<String, Object> data, String correlationId) {
        EventEnvelope envelope = new EventEnvelope();
        envelope.setEventId(UUID.randomUUID().toString());
        envelope.setEventType(eventType);
        envelope.setEventVersion(version);
        envelope.setOccurredAt(Instant.now().toString());
        envelope.setProducer(PRODUCER);
        envelope.setCorrelationId(correlationId);
        envelope.setData(data);
        try {
            String payload = objectMapper.writeValueAsString(envelope);
            OutboxEvent outbox = new OutboxEvent();
            outbox.setId(envelope.getEventId());
            outbox.setEventType(eventType);
            outbox.setRoutingKey(routingKey);
            outbox.setPayload(payload);
            outbox.setCreatedAt(java.time.LocalDateTime.now());
            outbox.setAttempts(0);
            outboxEventRepository.save(outbox);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize outbox event {}", eventType, e);
            throw new IllegalStateException("Unable to serialize event", e);
        }
    }
}
