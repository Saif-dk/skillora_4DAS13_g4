package tn.esprit.skillora.payment.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.skillora.payment.domain.OutboxEvent;
import tn.esprit.skillora.payment.messaging.PaymentEventEnvelope;
import tn.esprit.skillora.payment.repository.OutboxEventRepository;
import tn.esprit.skillora.payment.security.CorrelationIdContext;

import java.time.Instant;
import java.util.UUID;

@Service
public class PaymentEventOutbox {

    public static final String EXCHANGE = "skillora.events";
    public static final String PRODUCER = "skillora-payment-service";

    private final OutboxEventRepository outboxEvents;
    private final ObjectMapper objectMapper;

    public PaymentEventOutbox(OutboxEventRepository outboxEvents, ObjectMapper objectMapper) {
        this.outboxEvents = outboxEvents;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public UUID enqueue(String eventType, String routingKey, Object data) {
        return enqueue(eventType, routingKey, data, CorrelationIdContext.currentOrNew());
    }

    @Transactional
    public UUID enqueue(String eventType, String routingKey, Object data, String correlationId) {
        UUID eventId = UUID.randomUUID();
        Instant now = Instant.now();
        PaymentEventEnvelope<Object> envelope = new PaymentEventEnvelope<>(
                eventId, eventType, 1, now, PRODUCER, correlationId, data);
        try {
            String payload = objectMapper.writeValueAsString(envelope);
            outboxEvents.save(new OutboxEvent(eventId, eventType, routingKey, payload, correlationId, now));
            return eventId;
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize payment event " + eventType, exception);
        }
    }
}
