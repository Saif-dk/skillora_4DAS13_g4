package com.skillora.course.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillora.course.config.RabbitMQConfig;
import com.skillora.course.domain.entity.OutboxEvent;
import com.skillora.course.repository.OutboxEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Component
public class CourseEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(CourseEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;
    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;
    private final boolean enabled;
    private final String producer;

    public CourseEventPublisher(
            RabbitTemplate rabbitTemplate,
            OutboxEventRepository outboxEventRepository,
            ObjectMapper objectMapper,
            @Value("${skillora.events.enabled:true}") boolean enabled,
            @Value("${spring.application.name:skillora-course-service}") String producer) {
        this.rabbitTemplate = rabbitTemplate;
        this.outboxEventRepository = outboxEventRepository;
        this.objectMapper = objectMapper;
        this.enabled = enabled;
        this.producer = producer;
    }

    @Transactional
    public void publishCourseUnpublished(Long courseId, String reason) {
        LocalDateTime occurredAt = LocalDateTime.now();
        String eventId = UUID.randomUUID().toString();
        CourseUnpublishedEvent data = new CourseUnpublishedEvent(eventId, courseId, reason, occurredAt);
        EventEnvelope<CourseUnpublishedEvent> envelope = new EventEnvelope<>(
                eventId, "CourseUnpublished", 1, occurredAt, producer, eventId, data);
        queue(envelope, RabbitMQConfig.COURSE_UNPUBLISHED_ROUTING_KEY);
    }

    private <T> void queue(EventEnvelope<T> envelope, String routingKey) {
        try {
            OutboxEvent outbox = new OutboxEvent();
            outbox.setEventId(envelope.eventId());
            outbox.setEventType(envelope.eventType());
            outbox.setRoutingKey(routingKey);
            outbox.setPayload(objectMapper.writeValueAsString(envelope));
            outbox.setCreatedAt(envelope.occurredAt());
            outboxEventRepository.save(outbox);
            log.info("Queued outbox event type={} eventId={}", envelope.eventType(), envelope.eventId());
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialize event " + envelope.eventType(), e);
        }
    }

    @Scheduled(fixedDelayString = "${skillora.events.outbox.delay-ms:1500}")
    @Transactional
    public void relayOutbox() {
        if (!enabled) {
            return;
        }
        for (OutboxEvent outbox : outboxEventRepository.findTop50ByPublishedAtIsNullOrderByCreatedAtAsc()) {
            try {
                Object payload = objectMapper.readValue(outbox.getPayload(), Object.class);
                rabbitTemplate.convertAndSend(RabbitMQConfig.SKILLORA_EXCHANGE, outbox.getRoutingKey(), payload);
                outbox.setPublishedAt(LocalDateTime.now());
                log.info("Published outbox event type={} eventId={}", outbox.getEventType(), outbox.getEventId());
            } catch (AmqpException | JsonProcessingException ex) {
                outbox.setAttempts(outbox.getAttempts() + 1);
                log.warn("Outbox publish failed eventId={} attempts={}", outbox.getEventId(), outbox.getAttempts());
            }
        }
    }
}
