package tn.esprit.examen.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.esprit.examen.dto.CourseUnpublishedEvent;
import tn.esprit.examen.model.Examen;
import tn.esprit.examen.model.ProcessedEvent;
import tn.esprit.examen.repository.ExamenRepository;
import tn.esprit.examen.repository.ProcessedEventRepository;
import tn.esprit.examen.repository.QuestionRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CourseLifecycleServiceTest {

    @Mock ExamenRepository examenRepository;
    @Mock QuestionRepository questionRepository;
    @Mock ProcessedEventRepository processedEventRepository;

    @Test
    void deletedCourseDeletesQuestionsThenExams() {
        Examen exam = Examen.builder().id("exam-1").courseId("12").build();
        CourseLifecycleService service = new CourseLifecycleService(
                examenRepository, questionRepository, processedEventRepository);
        when(processedEventRepository.findByEventIdAndConsumer("event-1", "skillora-assessment-service"))
                .thenReturn(Optional.empty());
        when(examenRepository.findByCourseId("12")).thenReturn(List.of(exam));

        service.handleCourseUnpublished(event("event-1", 12L, "DELETED"));

        verify(questionRepository).deleteByExamenId("exam-1");
        verify(examenRepository).delete(exam);
    }

    @Test
    void unpublishedCourseLeavesExamsUntouched() {
        CourseLifecycleService service = new CourseLifecycleService(
                examenRepository, questionRepository, processedEventRepository);
        when(processedEventRepository.findByEventIdAndConsumer("event-1", "skillora-assessment-service"))
                .thenReturn(Optional.empty());

        service.handleCourseUnpublished(event("event-1", 12L, "UNPUBLISHED"));

        verify(examenRepository, never()).findByCourseId(org.mockito.ArgumentMatchers.anyString());
        verify(questionRepository, never()).deleteByExamenId(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void duplicateEventIsIgnored() {
        CourseLifecycleService service = new CourseLifecycleService(
                examenRepository, questionRepository, processedEventRepository);
        when(processedEventRepository.findByEventIdAndConsumer("event-1", "skillora-assessment-service"))
                .thenReturn(Optional.of(ProcessedEvent.builder().eventId("event-1").build()));

        service.handleCourseUnpublished(event("event-1", 12L, "DELETED"));

        verify(examenRepository, never()).findByCourseId(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void malformedEventIsRejected() {
        CourseLifecycleService service = new CourseLifecycleService(
                examenRepository, questionRepository, processedEventRepository);

        assertThrows(IllegalArgumentException.class,
                () -> service.handleCourseUnpublished(event(null, 12L, "DELETED")));

        verify(processedEventRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    private CourseUnpublishedEvent event(String eventId, Long courseId, String reason) {
        return new CourseUnpublishedEvent(
                eventId,
                "CourseUnpublished",
                1,
                Instant.now(),
                "skillora-course-service",
                "correlation-1",
                new CourseUnpublishedEvent.Data(eventId, courseId, reason, Instant.now().toString()));
    }
}
