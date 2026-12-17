package com.skillora.course.event;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillora.course.config.RabbitMQConfig;
import com.skillora.course.service.EventLogService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Component
public class CourseEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(CourseEventPublisher.class);
    private static final String PRODUCER = "course-service";

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;
    private final EventLogService eventLogService;
    private final boolean enabled;

    public CourseEventPublisher(RabbitTemplate rabbitTemplate,
                                ObjectMapper objectMapper,
                                EventLogService eventLogService) {
        this(rabbitTemplate, objectMapper, eventLogService, true);
    }

    @Autowired
    public CourseEventPublisher(RabbitTemplate rabbitTemplate,
                                ObjectMapper objectMapper,
                                EventLogService eventLogService,
                                @Value("${skillora.events.enabled:true}") boolean enabled) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
        this.eventLogService = eventLogService;
        this.enabled = enabled;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onDomainEvent(CourseDomainEvent domainEvent) {
        if (domainEvent == null) {
            return;
        }
        publish(domainEvent.routingKey(), domainEvent.payload());
    }

    public void publish(String routingKey, Object payload) {
        String eventId = UUID.randomUUID().toString();
        Instant occurredAt = Instant.now();
        Map<String, Object> payloadMap = toMap(payload);
        SkilloraEvent event = new SkilloraEvent(eventId, routingKey, occurredAt, PRODUCER, payloadMap);

        if (!enabled) {
            log.info("Publication désactivée (skillora.events.enabled=false) routingKey={} eventId={}", routingKey, eventId);
            return;
        }

        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.SKILLORA_EXCHANGE, routingKey, event);
            eventLogService.record(
                    eventId,
                    routingKey,
                    EventLogService.DIRECTION_PUBLISHED,
                    EventLogService.STATUS_OK,
                    event,
                    occurredAt
            );
            log.info("Événement publié routingKey={} eventId={}", routingKey, eventId);
        } catch (AmqpException ex) {
            log.warn("RabbitMQ indisponible, événement {} non publié (eventId={}) : {}", routingKey, eventId, ex.getMessage());
            eventLogService.record(
                    eventId,
                    routingKey,
                    EventLogService.DIRECTION_PUBLISHED,
                    EventLogService.STATUS_FAILED,
                    event,
                    occurredAt
            );
        }
    }

    private Map<String, Object> toMap(Object payload) {
        if (payload == null) {
            return Map.of();
        }
        return objectMapper.convertValue(payload, new TypeReference<>() {});
    }
}
