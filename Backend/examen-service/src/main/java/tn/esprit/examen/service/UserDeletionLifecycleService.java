package tn.esprit.examen.service;

import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import tn.esprit.examen.config.RabbitMQConfig;
import tn.esprit.examen.dto.UserDeletionRequestedEvent;
import tn.esprit.examen.model.Examen;
import tn.esprit.examen.model.ProcessedEvent;
import tn.esprit.examen.repository.ExamenRepository;
import tn.esprit.examen.repository.ProcessedEventRepository;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserDeletionLifecycleService {

    public static final String CONSUMER = "assessment";

    private final ExamenRepository examenRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final RabbitTemplate rabbitTemplate;

    public void handleUserDeletionRequested(UserDeletionRequestedEvent event) {
        validate(event);
        String eventId = event.eventId();
        boolean alreadyProcessed = processedEventRepository
                .findByEventIdAndConsumer(eventId, CONSUMER).isPresent();

        if (!alreadyProcessed) {
            if ("TEACHER".equalsIgnoreCase(event.data().role())) {
                List<Examen> ownedExams = examenRepository.findByTeacherId(event.data().userId());
                for (Examen exam : ownedExams) {
                    exam.setTeacherId("DELETED_USER");
                    examenRepository.save(exam);
                }
            } else if (!"STUDENT".equalsIgnoreCase(event.data().role())) {
                throw new IllegalArgumentException("Unsupported role in user deletion event");
            }

            try {
                processedEventRepository.save(ProcessedEvent.builder()
                        .id(eventId + ":" + CONSUMER)
                        .eventId(eventId)
                        .consumer(CONSUMER)
                        .processedAt(Instant.now())
                        .build());
            } catch (DuplicateKeyException ignored) {
                alreadyProcessed = true;
            }
        }

        publishCompletion(event);
    }

    private void publishCompletion(UserDeletionRequestedEvent event) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("userId", event.data().userId());
        data.put("deletionRequestId", event.data().deletionRequestId());
        data.put("serviceName", "assessment");

        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("eventId", UUID.randomUUID().toString());
        envelope.put("eventType", "UserDeletionCompleted");
        envelope.put("eventVersion", 1);
        envelope.put("occurredAt", Instant.now());
        envelope.put("producer", "skillora-assessment-service");
        envelope.put("correlationId", event.correlationId());
        envelope.put("data", data);
        rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE,
                "user.deletion.completed", envelope);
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
}
