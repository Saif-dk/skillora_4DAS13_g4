package tn.esprit.examen.service;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import tn.esprit.examen.dto.CourseUnpublishedEvent;
import tn.esprit.examen.model.Examen;
import tn.esprit.examen.model.ProcessedEvent;
import tn.esprit.examen.repository.ExamenRepository;
import tn.esprit.examen.repository.ProcessedEventRepository;
import tn.esprit.examen.repository.QuestionRepository;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CourseLifecycleService {

    public static final String CONSUMER = "skillora-assessment-service";

    private final ExamenRepository examenRepository;
    private final QuestionRepository questionRepository;
    private final ProcessedEventRepository processedEventRepository;

    public void handleCourseUnpublished(CourseUnpublishedEvent event) {
        validate(event);
        if (processedEventRepository.findByEventIdAndConsumer(event.eventId(), CONSUMER).isPresent()) {
            return;
        }

        if ("DELETED".equalsIgnoreCase(event.data().reason())) {
            String courseId = String.valueOf(event.data().courseId());
            List<Examen> exams = examenRepository.findByCourseId(courseId);
            for (Examen exam : exams) {
                questionRepository.deleteByExamenId(exam.getId());
                examenRepository.delete(exam);
            }
        }

        try {
            processedEventRepository.save(ProcessedEvent.builder()
                    .id(event.eventId() + ":" + CONSUMER)
                    .eventId(event.eventId())
                    .consumer(CONSUMER)
                    .processedAt(Instant.now())
                    .build());
        } catch (DuplicateKeyException ignored) {
            // Replay-safe: another delivery already recorded the event.
        }
    }

    private void validate(CourseUnpublishedEvent event) {
        if (event == null
                || event.eventId() == null || event.eventId().isBlank()
                || !"CourseUnpublished".equals(event.eventType())
                || event.eventVersion() != 1
                || event.data() == null
                || event.data().eventId() == null || event.data().eventId().isBlank()
                || event.data().courseId() == null
                || event.data().reason() == null || event.data().reason().isBlank()) {
            throw new IllegalArgumentException("Malformed CourseUnpublished event");
        }
        if (!event.eventId().equals(event.data().eventId())) {
            throw new IllegalArgumentException("CourseUnpublished event IDs do not match");
        }
        if (!"DELETED".equalsIgnoreCase(event.data().reason())
                && !"UNPUBLISHED".equalsIgnoreCase(event.data().reason())) {
            throw new IllegalArgumentException("Unsupported CourseUnpublished reason");
        }
    }
}
