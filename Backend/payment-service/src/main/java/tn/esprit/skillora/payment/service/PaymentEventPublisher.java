package tn.esprit.skillora.payment.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tn.esprit.skillora.payment.config.RabbitConfig;
import tn.esprit.skillora.payment.event.PaymentDomainEvent;
import tn.esprit.skillora.payment.event.SkilloraEvent;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class PaymentEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(PaymentEventPublisher.class);
    private static final String PRODUCER = "payment-service";

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;
    private final EventLogService eventLogService;

    public PaymentEventPublisher(RabbitTemplate rabbitTemplate,
                                 ObjectMapper objectMapper,
                                 EventLogService eventLogService) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
        this.eventLogService = eventLogService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onDomainEvent(PaymentDomainEvent domainEvent) {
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
