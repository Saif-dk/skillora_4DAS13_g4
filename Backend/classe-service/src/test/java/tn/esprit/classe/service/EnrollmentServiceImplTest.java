package tn.esprit.classe.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import tn.esprit.classe.dto.EnrollmentRequest;
import tn.esprit.classe.dto.EnrollmentResponse;
import tn.esprit.classe.event.ClasseDomainEvent;
import tn.esprit.classe.exception.ForbiddenOperationException;
import tn.esprit.classe.model.Classroom;
import tn.esprit.classe.model.ClassroomStatus;
import tn.esprit.classe.model.Enrollment;
import tn.esprit.classe.model.EnrollmentStatus;
import tn.esprit.classe.repository.ClassroomRepository;
import tn.esprit.classe.repository.EnrollmentRepository;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EnrollmentServiceImplTest {

    @Mock
    private EnrollmentRepository enrollmentRepository;
    @Mock
    private ClassroomRepository classroomRepository;
    @Mock
    private UserDirectoryService userDirectoryService;
    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    private EnrollmentServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new EnrollmentServiceImpl(
                enrollmentRepository, classroomRepository, userDirectoryService, applicationEventPublisher);
    }

    @Test
    void enrollVerifiesActiveStudentSavesPendingAndPublishesCreatedEvent() {
        Classroom classroom = new Classroom();
        classroom.setId(5L);
        classroom.setCourseId(100L);
        classroom.setCapacity(20);
        classroom.setStatus(ClassroomStatus.ACTIVE);

        when(classroomRepository.findById(5L)).thenReturn(Optional.of(classroom));
        when(enrollmentRepository.findByClassroomIdAndStudentId(5L, "stu-1")).thenReturn(Optional.empty());
        when(enrollmentRepository.countByClassroomIdAndStatusNot(5L, EnrollmentStatus.CANCELLED)).thenReturn(0L);
        when(enrollmentRepository.save(any(Enrollment.class))).thenAnswer(inv -> {
            Enrollment e = inv.getArgument(0);
            e.setId(12L);
            return e;
        });

        EnrollmentRequest req = new EnrollmentRequest();
        req.setStudentId("stu-1");
        EnrollmentResponse response = service.enroll(5L, req);

        assertThat(response.getId()).isEqualTo(12L);
        assertThat(response.getStatus()).isEqualTo("PENDING_PAYMENT");
        verify(userDirectoryService).verifyStudentActive("stu-1");

        ArgumentCaptor<ClasseDomainEvent> captor = ArgumentCaptor.forClass(ClasseDomainEvent.class);
        verify(applicationEventPublisher).publishEvent(captor.capture());
        assertThat(captor.getValue().routingKey()).isEqualTo("class.enrollment.created");
    }

    @Test
    void enrollThrows403WhenStudentInactive() {
        doThrow(new ForbiddenOperationException("Compte désactivé"))
                .when(userDirectoryService).verifyStudentActive("stu-1");

        EnrollmentRequest req = new EnrollmentRequest();
        req.setStudentId("stu-1");

        assertThatThrownBy(() -> service.enroll(5L, req))
                .isInstanceOf(ForbiddenOperationException.class);
        verify(enrollmentRepository, never()).save(any());
    }

    @Test
    void hasActiveEnrollmentInCourseDelegatesToRepository() {
        when(enrollmentRepository.existsByClassroomCourseIdAndStudentIdAndStatus(100L, "stu-1", EnrollmentStatus.ACTIVE))
                .thenReturn(true);

        assertThat(service.hasActiveEnrollmentInCourse(100L, "stu-1")).isTrue();
        assertThat(service.hasActiveEnrollmentInCourse(100L, "stu-2")).isFalse();
    }
}
