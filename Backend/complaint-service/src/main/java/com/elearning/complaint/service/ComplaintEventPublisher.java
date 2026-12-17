package com.elearning.complaint.service;

import com.elearning.complaint.config.RabbitConfig;
import com.elearning.complaint.event.ComplaintDomainEvent;
import com.elearning.complaint.event.SkilloraEvent;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class ComplaintEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(ComplaintEventPublisher.class);
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private final RabbitTemplate rabbitTemplate;
    private final EventLogService eventLogService;
    private final ObjectMapper objectMapper;

    public ComplaintEventPublisher(RabbitTemplate rabbitTemplate,
                                   EventLogService eventLogService,
                                   ObjectMapper objectMapper) {
        this.rabbitTemplate = rabbitTemplate;
        this.eventLogService = eventLogService;
        this.objectMapper = objectMapper;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onComplaintDomainEvent(ComplaintDomainEvent domainEvent) {
        publish(domainEvent.routingKey(), domainEvent.payload());
    }

    public void publish(String routingKey, Object payload) {
        String eventId = UUID.randomUUID().toString();
        Instant now = Instant.now();
        Map<String, Object> payloadMap = objectMapper.convertValue(payload, MAP_TYPE);
        SkilloraEvent event = new SkilloraEvent(eventId, routingKey, now, "complaint-service", payloadMap);

        try {
            rabbitTemplate.convertAndSend(RabbitConfig.EXCHANGE_NAME, routingKey, event);
            eventLogService.logEvent(eventId, routingKey, "PUBLISHED", "OK", event, now);
        } catch (AmqpException ex) {
            log.warn("Failed to publish RabbitMQ event {} ({}): {}", routingKey, eventId, ex.getMessage());
            eventLogService.logEvent(eventId, routingKey, "PUBLISHED", "FAILED", event, now);
        }
    }
}
