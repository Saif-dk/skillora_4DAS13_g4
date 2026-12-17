package tn.esprit.classe.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tn.esprit.classe.config.RabbitMQConfig;
import tn.esprit.classe.event.ClasseDomainEvent;
import tn.esprit.classe.event.SkilloraEvent;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class ClasseEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(ClasseEventPublisher.class);
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private final RabbitTemplate rabbitTemplate;
    private final EventLogService eventLogService;
    private final ObjectMapper objectMapper;

    public ClasseEventPublisher(RabbitTemplate rabbitTemplate,
                                EventLogService eventLogService,
                                ObjectMapper objectMapper) {
        this.rabbitTemplate = rabbitTemplate;
        this.eventLogService = eventLogService;
        this.objectMapper = objectMapper;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onDomainEvent(ClasseDomainEvent domainEvent) {
        publish(domainEvent.routingKey(), domainEvent.payload());
    }

    public void publish(String routingKey, Object payload) {
        String eventId = UUID.randomUUID().toString();
        Instant now = Instant.now();
        Map<String, Object> payloadMap = objectMapper.convertValue(payload, MAP_TYPE);
        SkilloraEvent event = new SkilloraEvent(eventId, routingKey, now, "classe-service", payloadMap);

        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE_NAME, routingKey, event);
            eventLogService.logEvent(eventId, routingKey, "PUBLISHED", "OK", event, now);
        } catch (AmqpException ex) {
            log.warn("Failed to publish RabbitMQ event {} ({}): {}", routingKey, eventId, ex.getMessage());
            eventLogService.logEvent(eventId, routingKey, "PUBLISHED", "FAILED", event, now);
        }
    }
}
