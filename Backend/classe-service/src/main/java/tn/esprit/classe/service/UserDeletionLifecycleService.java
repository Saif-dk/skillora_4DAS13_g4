package tn.esprit.classe.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.classe.dto.EventEnvelope;
import tn.esprit.classe.dto.UserDeletionRequestedEvent;
import tn.esprit.classe.model.Classroom;
import tn.esprit.classe.model.ClassroomStatus;
import tn.esprit.classe.model.Enrollment;
import tn.esprit.classe.model.EnrollmentStatus;
import tn.esprit.classe.model.OutboxEvent;
import tn.esprit.classe.model.ProcessedEvent;
import tn.esprit.classe.repository.ClassroomRepository;
import tn.esprit.classe.repository.EnrollmentRepository;
import tn.esprit.classe.repository.OutboxEventRepository;
import tn.esprit.classe.repository.ProcessedEventRepository;

import java.time.Instant;
import java.time.LocalDateTime;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserDeletionLifecycleService {

    public static final String CONSUMER = "classroom";

    private final EnrollmentRepository enrollmentRepository;
    private final ClassroomRepository classroomRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public void handleDeletionRequested(UserDeletionRequestedEvent event) {
        validate(event);
        if (processedEventRepository.existsByEventIdAndConsumer(event.eventId(), CONSUMER)) {
            // The processed marker and completion outbox row are committed in the same
            // relational transaction. Do not reinsert the deterministic outbox primary key.
            return;
        }

        String userId = event.data().userId();
        for (Enrollment enrollment : enrollmentRepository.findByStudentId(userId)) {
            if (enrollment.getStatus() == EnrollmentStatus.PENDING_PAYMENT
                    || enrollment.getStatus() == EnrollmentStatus.ACTIVE) {
                enrollment.setStatus(EnrollmentStatus.CANCELLED);
                enrollmentRepository.save(enrollment);
            }
        }

        if ("TEACHER".equalsIgnoreCase(event.data().role())) {
            for (Classroom classroom : classroomRepository.findByInstructorId(userId)) {
                classroom.setInstructorId("DELETED_USER");
                classroom.setStatus(ClassroomStatus.INACTIVE);
                classroomRepository.save(classroom);
            }
        }

        ProcessedEvent processed = new ProcessedEvent();
        processed.setEventId(event.eventId());
        processed.setConsumer(CONSUMER);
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
        if (!"STUDENT".equalsIgnoreCase(event.data().role())
                && !"TEACHER".equalsIgnoreCase(event.data().role())
                && !"ADMIN".equalsIgnoreCase(event.data().role())) {
            throw new IllegalArgumentException("Unsupported role in deletion event");
        }
    }

    private void enqueueCompletion(UserDeletionRequestedEvent event) {
        String completionEventId = UUID.nameUUIDFromBytes(
                ("classroom:" + event.data().deletionRequestId()).getBytes(StandardCharsets.UTF_8)).toString();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("userId", event.data().userId());
        data.put("deletionRequestId", event.data().deletionRequestId());
        data.put("serviceName", "classroom");

        EventEnvelope envelope = new EventEnvelope();
        envelope.setEventId(completionEventId);
        envelope.setEventType("UserDeletionCompleted");
        envelope.setEventVersion(1);
        envelope.setOccurredAt(Instant.now().toString());
        envelope.setProducer("skillora-classroom-service");
        envelope.setCorrelationId(event.correlationId());
        envelope.setData(data);

        try {
            String payload = objectMapper.writeValueAsString(envelope);
            OutboxEvent outbox = new OutboxEvent();
            outbox.setId(completionEventId);
            outbox.setEventType("UserDeletionCompleted");
            outbox.setRoutingKey("user.deletion.completed");
            outbox.setPayload(payload);
            outbox.setCreatedAt(LocalDateTime.now());
            outbox.setAttempts(0);
            outboxEventRepository.save(outbox);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize Classroom deletion completion", exception);
        }
    }
}
