package tn.esprit.examen.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import tn.esprit.examen.dto.UserDeletionRequestedEvent;
import tn.esprit.examen.model.Examen;
import tn.esprit.examen.repository.ExamenRepository;
import tn.esprit.examen.repository.ProcessedEventRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserDeletionLifecycleServiceTest {

    @Mock ExamenRepository examenRepository;
    @Mock ProcessedEventRepository processedEventRepository;
    @Mock RabbitTemplate rabbitTemplate;

    @Test
    void teacherDeletionAnonymizesAttributionAndPreservesExams() {
        Examen exam = Examen.builder().id("exam-1").teacherId("teacher-1").build();
        when(processedEventRepository.findByEventIdAndConsumer("event-1", "assessment"))
                .thenReturn(Optional.empty());
        when(examenRepository.findByTeacherId("teacher-1")).thenReturn(List.of(exam));
        UserDeletionLifecycleService service = new UserDeletionLifecycleService(
                examenRepository, processedEventRepository, rabbitTemplate);

        service.handleUserDeletionRequested(event("teacher-1", "TEACHER"));

        assertEquals("DELETED_USER", exam.getTeacherId());
        verify(examenRepository).save(exam);
        verify(rabbitTemplate).convertAndSend(anyString(), anyString(), any(Object.class));
    }

    @Test
    void studentDeletionPreservesExams() {
        UserDeletionLifecycleService service = new UserDeletionLifecycleService(
                examenRepository, processedEventRepository, rabbitTemplate);
        when(processedEventRepository.findByEventIdAndConsumer("event-1", "assessment"))
                .thenReturn(Optional.empty());

        service.handleUserDeletionRequested(event("student-1", "STUDENT"));

        verify(examenRepository, org.mockito.Mockito.never()).findByTeacherId(anyString());
        verify(rabbitTemplate).convertAndSend(anyString(), anyString(), any(Object.class));
    }

    private UserDeletionRequestedEvent event(String userId, String role) {
        return new UserDeletionRequestedEvent(
                "event-1",
                "UserDeletionRequested",
                1,
                Instant.now(),
                "skillora-user-service",
                "correlation-1",
                new UserDeletionRequestedEvent.Data(
                        userId, role, "deletion-1", Instant.now()));
    }
}
