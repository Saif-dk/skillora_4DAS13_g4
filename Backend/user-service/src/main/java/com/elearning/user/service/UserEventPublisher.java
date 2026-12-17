package com.elearning.user.service;

import com.elearning.user.config.RabbitConfig;
import com.elearning.user.event.SkilloraEvent;
import com.elearning.user.event.UserLifecyclePayload;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class UserEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(UserEventPublisher.class);
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private final RabbitTemplate rabbitTemplate;
    private final EventLogService eventLogService;
    private final ObjectMapper objectMapper;

    public UserEventPublisher(RabbitTemplate rabbitTemplate,
                              EventLogService eventLogService,
                              ObjectMapper objectMapper) {
        this.rabbitTemplate = rabbitTemplate;
        this.eventLogService = eventLogService;
        this.objectMapper = objectMapper;
    }

    public void publishUserEvent(String routingKey, UserLifecyclePayload payload) {
        String eventId = UUID.randomUUID().toString();
        Instant now = Instant.now();
        Map<String, Object> payloadMap = objectMapper.convertValue(payload, MAP_TYPE);
        SkilloraEvent event = new SkilloraEvent(eventId, routingKey, now, "user-service", payloadMap);

        try {
            rabbitTemplate.convertAndSend(RabbitConfig.EXCHANGE_NAME, routingKey, event);
            eventLogService.logEvent(eventId, routingKey, "PUBLISHED", "OK", event, now);
        } catch (AmqpException ex) {
            log.warn("Failed to publish RabbitMQ event {} ({}): {}", routingKey, eventId, ex.getMessage());
            eventLogService.logEvent(eventId, routingKey, "PUBLISHED", "FAILED", event, now);
        }
    }
}
