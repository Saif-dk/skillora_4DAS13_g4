package com.elearning.forum.event;

import com.elearning.forum.config.RabbitMQConfig;
import com.elearning.forum.model.OutboxEvent;
import com.elearning.forum.model.OutboxStatus;
import com.elearning.forum.repository.OutboxEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Component
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
    private static final int MAX_ERROR_LENGTH = 1000;
    private static final Duration LOCK_DURATION = Duration.ofSeconds(30);

    private final MongoTemplate mongoTemplate;
    private final OutboxEventRepository outboxEventRepository;
    private final RabbitTemplate rabbitTemplate;
    private final int batchSize;
    private final int maxAttempts;
    private final long confirmTimeoutMs;
    private final Duration staleAfter;
    private volatile Instant lastStaleAlert = Instant.EPOCH;

    public OutboxPublisher(
            MongoTemplate mongoTemplate,
            OutboxEventRepository outboxEventRepository,
            RabbitTemplate rabbitTemplate,
            @Value("${messaging.outbox.batch-size:25}") int batchSize,
            @Value("${messaging.outbox.max-attempts:10}") int maxAttempts,
            @Value("${app.events.confirm-timeout-ms:2000}") long confirmTimeoutMs,
            @Value("${messaging.outbox.stale-after-seconds:180}") long staleAfterSeconds) {
        this.mongoTemplate = mongoTemplate;
        this.outboxEventRepository = outboxEventRepository;
        this.rabbitTemplate = rabbitTemplate;
        this.batchSize = batchSize;
        this.maxAttempts = maxAttempts;
        this.confirmTimeoutMs = confirmTimeoutMs;
        this.staleAfter = Duration.ofSeconds(staleAfterSeconds);
    }

    @Scheduled(fixedDelayString = "${messaging.outbox.interval-ms:1500}")
    public void publishDueEvents() {
        List<OutboxEvent> claimed = claimDueEvents(Instant.now());
        for (OutboxEvent event : claimed) {
            try {
                publishRawJson(event);
                markPublished(event, Instant.now());
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                markFailedAttempt(event, Instant.now(), "Interrupted waiting for broker confirm");
                break;
            } catch (Exception ex) {
                String reason = ex.getMessage() != null && !ex.getMessage().isBlank()
                        ? ex.getMessage()
                        : ex.getClass().getSimpleName();
                markFailedAttempt(event, Instant.now(), reason);
            }
        }
        checkStalePendingEvents();
    }

    private List<OutboxEvent> claimDueEvents(Instant now) {
        List<OutboxEvent> claimed = new ArrayList<>();
        Instant lockUntil = now.plus(LOCK_DURATION);
        for (int i = 0; i < batchSize; i++) {
            Criteria unlocked = new Criteria().orOperator(
                    Criteria.where("lockedUntil").exists(false),
                    Criteria.where("lockedUntil").is(null),
                    Criteria.where("lockedUntil").lt(now)
            );
            Query query = new Query(new Criteria().andOperator(
                    Criteria.where("status").is(OutboxStatus.PENDING),
                    Criteria.where("nextAttemptAt").lte(now),
                    unlocked
            )).with(Sort.by(Sort.Direction.ASC, "createdAt"));

            Update update = new Update().set("lockedUntil", lockUntil);
            OutboxEvent locked = mongoTemplate.findAndModify(
                    query,
                    update,
                    FindAndModifyOptions.options().returnNew(true),
                    OutboxEvent.class
            );
            if (locked == null) {
                break;
            }
            claimed.add(locked);
        }
        return claimed;
    }

    void publishRawJson(OutboxEvent event) throws Exception {
        MessageProperties props = new MessageProperties();
        props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        props.setContentEncoding(StandardCharsets.UTF_8.name());
        props.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        props.setMessageId(event.getId());
        props.setCorrelationId(event.getCorrelationId());
        props.setHeader("eventType", event.getEventType());
        props.setHeader("eventVersion", ForumEventOutbox.EVENT_VERSION);

        // Send UTF-8 bytes directly to bypass Jackson2JsonMessageConverter and avoid double-serialization.
        Message message = new Message(event.getPayload().getBytes(StandardCharsets.UTF_8), props);
        CorrelationData correlationData = new CorrelationData(event.getId());

        rabbitTemplate.send(RabbitMQConfig.SKILLORA_EXCHANGE, event.getRoutingKey(), message, correlationData);

        CorrelationData.Confirm confirm = correlationData.getFuture().get(confirmTimeoutMs, TimeUnit.MILLISECONDS);
        if (confirm == null || !confirm.isAck()) {
            String reason = confirm != null && confirm.getReason() != null ? confirm.getReason() : "null confirm";
            throw new AmqpException("Broker NACK: " + reason);
        }
        if (correlationData.getReturned() != null) {
            throw new AmqpException("Message returned as unroutable");
        }
    }

    private void markPublished(OutboxEvent event, Instant now) {
        Query query = Query.query(Criteria.where("_id").is(event.getId()));
        Update update = new Update()
                .set("status", OutboxStatus.PUBLISHED)
                .set("publishedAt", now)
                .unset("lockedUntil")
                .unset("lastError");
        mongoTemplate.updateFirst(query, update, OutboxEvent.class);
        log.info("Published {} eventId={} correlationId={}",
                event.getEventType(), event.getId(), event.getCorrelationId());
    }

    private void markFailedAttempt(OutboxEvent event, Instant now, String error) {
        int newAttempts = event.getAttempts() + 1;
        long backoffSeconds = Math.min(300L, 1L << Math.min(newAttempts, 8));
        OutboxStatus nextStatus = newAttempts >= maxAttempts ? OutboxStatus.FAILED : OutboxStatus.PENDING;
        String truncated = error.length() > MAX_ERROR_LENGTH ? error.substring(0, MAX_ERROR_LENGTH) : error;

        Query query = Query.query(Criteria.where("_id").is(event.getId()));
        Update update = new Update()
                .set("attempts", newAttempts)
                .set("status", nextStatus)
                .set("nextAttemptAt", now.plusSeconds(backoffSeconds))
                .set("lastError", truncated)
                .unset("lockedUntil");
        mongoTemplate.updateFirst(query, update, OutboxEvent.class);

        log.error("Failed to publish {} eventId={} attempts={} status={}: {}",
                event.getEventType(), event.getId(), newAttempts, nextStatus, truncated);
    }

    private void checkStalePendingEvents() {
        Instant now = Instant.now();
        outboxEventRepository.findFirstByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING).ifPresent(oldest -> {
            if (oldest.getCreatedAt() == null) {
                return;
            }
            Duration age = Duration.between(oldest.getCreatedAt(), now);
            if (age.compareTo(staleAfter) > 0 && now.isAfter(lastStaleAlert.plusSeconds(60))) {
                lastStaleAlert = now;
                log.error("Oldest PENDING outbox event is stale eventId={} eventType={} ageSeconds={} attempts={}",
                        oldest.getId(), oldest.getEventType(), age.toSeconds(), oldest.getAttempts());
            }
        });
    }
}
