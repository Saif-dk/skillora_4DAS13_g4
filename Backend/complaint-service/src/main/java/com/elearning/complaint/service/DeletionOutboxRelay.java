package com.elearning.complaint.service;

import com.elearning.complaint.config.RabbitMQConfig;
import com.elearning.complaint.entity.OutboxEvent;
import com.elearning.complaint.repository.OutboxEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Component
public class DeletionOutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(DeletionOutboxRelay.class);
    private static final int MAX_ERROR_LENGTH = 1000;

    private final OutboxEventRepository outboxRepository;
    private final RabbitTemplate rabbitTemplate;
    private final long confirmTimeoutMs;

    public DeletionOutboxRelay(
            OutboxEventRepository outboxRepository,
            RabbitTemplate rabbitTemplate,
            @Value("${app.events.confirm-timeout-ms:2000}") long confirmTimeoutMs) {
        this.outboxRepository = outboxRepository;
        this.rabbitTemplate = rabbitTemplate;
        this.confirmTimeoutMs = confirmTimeoutMs;
    }

    @Scheduled(fixedDelayString = "${app.events.outbox.interval-ms:1500}")
    public void publishPendingEvents() {
        List<OutboxEvent> batch = outboxRepository
                .findTop50ByPublishedAtIsNullAndNextAttemptAtLessThanEqualOrderByCreatedAtAsc(Instant.now());

        for (OutboxEvent event : batch) {
            try {
                publish(event);
                event.setPublishedAt(Instant.now());
                event.setLastError(null);
                outboxRepository.save(event);
                log.info("Published deletion completion eventId={}", event.getId());
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                recordFailure(event, "Interrupted while waiting for RabbitMQ publisher confirm");
                return;
            } catch (Exception exception) {
                String message = exception.getMessage() == null
                        ? exception.getClass().getSimpleName()
                        : exception.getMessage();
                recordFailure(event, message);
            }
        }
    }

    private void publish(OutboxEvent event) throws Exception {
        MessageProperties properties = new MessageProperties();
        properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        properties.setContentEncoding(StandardCharsets.UTF_8.name());
        properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        properties.setMessageId(event.getId());
        properties.setCorrelationId(event.getCorrelationId());
        properties.setHeader("eventType", event.getEventType());

        Message message = new Message(event.getPayload().getBytes(StandardCharsets.UTF_8), properties);
        CorrelationData correlationData = new CorrelationData(event.getId());
        rabbitTemplate.send(RabbitMQConfig.EXCHANGE, event.getRoutingKey(), message, correlationData);

        CorrelationData.Confirm confirm = correlationData.getFuture()
                .get(confirmTimeoutMs, TimeUnit.MILLISECONDS);
        if (confirm == null || !confirm.isAck()) {
            String reason = confirm != null && confirm.getReason() != null
                    ? confirm.getReason() : "No publisher confirm received";
            throw new AmqpException("RabbitMQ publisher NACK: " + reason);
        }
        if (correlationData.getReturned() != null) {
            throw new AmqpException("RabbitMQ returned an unroutable message");
        }
    }

    private void recordFailure(OutboxEvent event, String error) {
        int attempts = event.getAttempts() + 1;
        long backoffSeconds = Math.min(300L, 1L << Math.min(attempts, 8));
        String safeError = error.length() > MAX_ERROR_LENGTH
                ? error.substring(0, MAX_ERROR_LENGTH) : error;

        event.setAttempts(attempts);
        event.setNextAttemptAt(Instant.now().plusSeconds(backoffSeconds));
        event.setLastError(safeError);
        outboxRepository.save(event);
        log.error("Could not publish outbox eventId={} attempt={} nextAttemptAt={} reason={}",
                event.getId(), attempts, event.getNextAttemptAt(), safeError);
    }
}
