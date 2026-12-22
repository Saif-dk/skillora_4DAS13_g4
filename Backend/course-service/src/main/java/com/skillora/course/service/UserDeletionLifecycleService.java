package com.skillora.course.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillora.course.config.RabbitMQConfig;
import com.skillora.course.domain.entity.Course;
import com.skillora.course.domain.entity.OutboxEvent;
import com.skillora.course.domain.entity.ProcessedEvent;
import com.skillora.course.domain.enumeration.CourseStatus;
import com.skillora.course.event.UserDeletionRequestedEvent;
import com.skillora.course.repository.CourseRepository;
import com.skillora.course.repository.OutboxEventRepository;
import com.skillora.course.repository.ProcessedEventRepository;
import com.skillora.course.security.JwtService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class UserDeletionLifecycleService {

    private final CourseRepository courseRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    public UserDeletionLifecycleService(CourseRepository courseRepository,
                                        ProcessedEventRepository processedEventRepository,
                                        OutboxEventRepository outboxEventRepository,
                                        ObjectMapper objectMapper) {
        this.courseRepository = courseRepository;
        this.processedEventRepository = processedEventRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void handleDeletionRequested(UserDeletionRequestedEvent event) {
        validate(event);
        if (processedEventRepository.existsByEventId(event.eventId())) {
            // The processed marker and completion outbox row are committed in the same
            // relational transaction. Recreating the deterministic event ID here would
            // violate the outbox unique constraint; the existing row is the retry source.
            return;
        }

        if ("TEACHER".equalsIgnoreCase(event.data().role())) {
            Long teacherId = JwtService.resolveNumericId(event.data().userId());
            List<Course> courses = courseRepository.findByTeacherId(teacherId);
            for (Course course : courses) {
                course.setStatus(CourseStatus.ARCHIVED);
                courseRepository.save(course);
            }
        }

        ProcessedEvent processed = new ProcessedEvent();
        processed.setEventId(event.eventId());
        processed.setEventType("UserDeletionRequested");
        processed.setProcessedAt(LocalDateTime.now());
        processedEventRepository.save(processed);
        enqueueCompletion(event);
    }

    private void validate(UserDeletionRequestedEvent event) {
        if (event == null
                || event.eventId() == null || event.eventId().isBlank()
                || !"UserDeletionRequested".equals(event.eventType())
                || event.eventVersion() != 1
                || event.data() == null
                || event.data().userId() == null || event.data().userId().isBlank()
                || event.data().role() == null || event.data().role().isBlank()
                || event.data().deletionRequestId() == null
                || event.data().deletionRequestId().isBlank()) {
            throw new IllegalArgumentException("Malformed UserDeletionRequested event");
        }
    }

    private void enqueueCompletion(UserDeletionRequestedEvent event) {
        String completionEventId = UUID.nameUUIDFromBytes(
                ("course:" + event.data().deletionRequestId()).getBytes(StandardCharsets.UTF_8)).toString();

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("userId", event.data().userId());
        data.put("deletionRequestId", event.data().deletionRequestId());
        data.put("serviceName", "course");

        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("eventId", completionEventId);
        envelope.put("eventType", "UserDeletionCompleted");
        envelope.put("eventVersion", 1);
        envelope.put("occurredAt", Instant.now().toString());
        envelope.put("producer", "skillora-course-service");
        envelope.put("correlationId", event.correlationId());
        envelope.put("data", data);
        try {
            OutboxEvent outbox = new OutboxEvent();
            outbox.setEventId(completionEventId);
            outbox.setEventType("UserDeletionCompleted");
            outbox.setRoutingKey(RabbitMQConfig.USER_DELETION_COMPLETED_ROUTING_KEY);
            outbox.setPayload(objectMapper.writeValueAsString(envelope));
            outbox.setCreatedAt(LocalDateTime.now());
            outbox.setAttempts(0);
            outboxEventRepository.save(outbox);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize Course deletion completion", exception);
        }
    }
}
