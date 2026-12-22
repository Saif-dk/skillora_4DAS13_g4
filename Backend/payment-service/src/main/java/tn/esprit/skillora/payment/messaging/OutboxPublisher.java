package tn.esprit.skillora.payment.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.skillora.payment.domain.OutboxEvent;
import tn.esprit.skillora.payment.repository.OutboxEventRepository;
import tn.esprit.skillora.payment.service.PaymentEventOutbox;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Component
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
    private static final int BATCH_SIZE = 25;

    private final OutboxEventRepository events;
    private final RabbitTemplate rabbitTemplate;
    private final Duration staleAfter;
    private volatile Instant lastStaleAlert = Instant.EPOCH;

    public OutboxPublisher(OutboxEventRepository events, RabbitTemplate rabbitTemplate,
                           @Value("${messaging.outbox.stale-after-seconds:180}") long staleAfterSeconds) {
        this.events = events;
        this.rabbitTemplate = rabbitTemplate;
        this.staleAfter = Duration.ofSeconds(staleAfterSeconds);
    }

    @Scheduled(fixedDelayString = "${messaging.outbox.interval-ms:1500}")
    @Transactional
    public void publishDueEvents() {
        List<OutboxEvent> due = events.findDueForUpdate(Instant.now(), PageRequest.of(0, BATCH_SIZE));
        for (OutboxEvent event : due) {
            try {
                publish(event);
                event.markPublished(Instant.now());
            } catch (Exception exception) {
                event.recordFailure(Instant.now(), exception.getMessage() == null
                        ? exception.getClass().getSimpleName()
                        : exception.getMessage());
                log.error("Outbox publish failed eventId={} type={} attempts={}",
                        event.getId(), event.getEventType(), event.getAttempts(), exception);
            }
        }
        events.findFirstByPublishedAtIsNullOrderByCreatedAtAsc().ifPresent(oldest -> {
            Duration age = Duration.between(oldest.getCreatedAt(), Instant.now());
            Instant now = Instant.now();
            if (age.compareTo(staleAfter) > 0 && now.isAfter(lastStaleAlert.plusSeconds(60))) {
                lastStaleAlert = now;
                log.error("Oldest unpublished payment event is stale eventId={} ageSeconds={} attempts={}",
                        oldest.getId(), age.toSeconds(), oldest.getAttempts());
            }
        });
    }

    private void publish(OutboxEvent event) throws Exception {
        CorrelationData correlationData = new CorrelationData(event.getId().toString());
        rabbitTemplate.convertAndSend(PaymentEventOutbox.EXCHANGE, event.getRoutingKey(), event.getPayload(),
                message -> {
                    message.getMessageProperties().setContentType("application/json");
                    message.getMessageProperties().setDeliveryMode(
                            org.springframework.amqp.core.MessageDeliveryMode.PERSISTENT);
                    message.getMessageProperties().setMessageId(event.getId().toString());
                    message.getMessageProperties().setCorrelationId(event.getCorrelationId());
                    return message;
                }, correlationData);
        CorrelationData.Confirm confirm = correlationData.getFuture().get(5, TimeUnit.SECONDS);
        if (!confirm.isAck()) {
            throw new AmqpException("RabbitMQ did not confirm event: " + confirm.getReason());
        }
        if (correlationData.getReturned() != null) {
            throw new AmqpException("RabbitMQ returned an unroutable event");
        }
    }
}
