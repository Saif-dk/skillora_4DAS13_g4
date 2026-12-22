package tn.esprit.classe.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.esprit.classe.dto.UserDeletionRequestedEvent;
import tn.esprit.classe.model.Classroom;
import tn.esprit.classe.model.ClassroomStatus;
import tn.esprit.classe.model.Enrollment;
import tn.esprit.classe.model.EnrollmentStatus;
import tn.esprit.classe.repository.ClassroomRepository;
import tn.esprit.classe.repository.EnrollmentRepository;
import tn.esprit.classe.repository.OutboxEventRepository;
import tn.esprit.classe.repository.ProcessedEventRepository;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserDeletionLifecycleServiceTest {

    @Mock EnrollmentRepository enrollmentRepository;
    @Mock ClassroomRepository classroomRepository;
    @Mock ProcessedEventRepository processedEventRepository;
    @Mock OutboxEventRepository outboxEventRepository;

    @Test
    void studentDeletionCancelsPendingAndActiveEnrollments() {
        Enrollment pending = new Enrollment();
        pending.setStatus(EnrollmentStatus.PENDING_PAYMENT);
        Enrollment active = new Enrollment();
        active.setStatus(EnrollmentStatus.ACTIVE);
        when(enrollmentRepository.findByStudentId("student-1"))
                .thenReturn(List.of(pending, active));

        UserDeletionLifecycleService service = new UserDeletionLifecycleService(
                enrollmentRepository, classroomRepository, processedEventRepository,
                outboxEventRepository, new ObjectMapper());

        service.handleDeletionRequested(event("student-1", "STUDENT"));

        assertEquals(EnrollmentStatus.CANCELLED, pending.getStatus());
        assertEquals(EnrollmentStatus.CANCELLED, active.getStatus());
        verify(enrollmentRepository).save(pending);
        verify(enrollmentRepository).save(active);
    }

    @Test
    void teacherDeletionDeactivatesOwnedClassroomsAndPreservesHistory() {
        Classroom classroom = new Classroom();
        classroom.setInstructorId("teacher-1");
        classroom.setStatus(ClassroomStatus.ACTIVE);
        when(classroomRepository.findByInstructorId("teacher-1"))
                .thenReturn(List.of(classroom));

        UserDeletionLifecycleService service = new UserDeletionLifecycleService(
                enrollmentRepository, classroomRepository, processedEventRepository,
                outboxEventRepository, new ObjectMapper());

        service.handleDeletionRequested(event("teacher-1", "TEACHER"));

        assertEquals("DELETED_USER", classroom.getInstructorId());
        assertEquals(ClassroomStatus.INACTIVE, classroom.getStatus());
        verify(classroomRepository).save(classroom);
    }

    private UserDeletionRequestedEvent event(String userId, String role) {
        return new UserDeletionRequestedEvent(
                "event-1", "UserDeletionRequested", 1, Instant.now(),
                "skillora-user-service", "correlation-1",
                new UserDeletionRequestedEvent.Data(
                        userId, role, "deletion-1", Instant.now()));
    }
}
