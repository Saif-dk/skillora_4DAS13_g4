package com.elearning.forum.service;

import com.elearning.forum.config.RabbitConfig;
import com.elearning.forum.event.ForumDomainEvent;
import com.elearning.forum.event.SkilloraEvent;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class ForumEventPublisher {

    private static final String PRODUCER = "forum-service";

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;
    private final EventLogService eventLogService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onDomainEvent(ForumDomainEvent domainEvent) {
        if (domainEvent == null) {
            return;
        }
        publish(domainEvent.routingKey(), domainEvent.payload());
    }

    public void publish(String routingKey, Object payload) {
        String eventId = UUID.randomUUID().toString();
        Instant occurredAt = Instant.now();
        Map<String, Object> payloadMap = payload == null
                ? Map.of()
                : objectMapper.convertValue(payload, new TypeReference<>() {});
        SkilloraEvent event = new SkilloraEvent(eventId, routingKey, occurredAt, PRODUCER, payloadMap);

        try {
            rabbitTemplate.convertAndSend(RabbitConfig.EXCHANGE_NAME, routingKey, event);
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
}
