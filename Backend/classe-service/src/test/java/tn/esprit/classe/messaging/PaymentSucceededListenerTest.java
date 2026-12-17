package tn.esprit.classe.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import tn.esprit.classe.dto.PaymentSucceededEvent;
import tn.esprit.classe.event.ClasseDomainEvent;
import tn.esprit.classe.event.SkilloraEvent;
import tn.esprit.classe.model.BlockedUser;
import tn.esprit.classe.model.Classroom;
import tn.esprit.classe.model.ClassroomStatus;
import tn.esprit.classe.model.Enrollment;
import tn.esprit.classe.model.EnrollmentStatus;
import tn.esprit.classe.repository.BlockedUserRepository;
import tn.esprit.classe.repository.ClassroomRepository;
import tn.esprit.classe.repository.EnrollmentRepository;
import tn.esprit.classe.service.EventLogService;
import tn.esprit.classe.service.PaymentEventService;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentSucceededListenerTest {

    @Mock
    private PaymentEventService paymentEventService;
    @Mock
    private BlockedUserRepository blockedUserRepository;
    @Mock
    private ClassroomRepository classroomRepository;
    @Mock
    private EnrollmentRepository enrollmentRepository;
    @Mock
    private EventLogService eventLogService;
    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    private PaymentSucceededListener listener;

    @BeforeEach
    void setUp() {
        listener = new PaymentSucceededListener(
                paymentEventService,
                blockedUserRepository,
                classroomRepository,
                enrollmentRepository,
                eventLogService,
                applicationEventPublisher,
                new ObjectMapper()
        );
    }

    @Test
    void handleEvent_logsDuplicate_whenAlreadyReceived() {
        SkilloraEvent event = new SkilloraEvent("e1", "user.deactivated", Instant.now(), "user-service", Map.of("userId", "u1"));
        when(eventLogService.isAlreadyReceived("e1")).thenReturn(true);

        listener.handleEvent(event);

        verify(blockedUserRepository, never()).save(any());
        verify(paymentEventService, never()).process(any());
        verify(eventLogService).logEvent(eq("e1"), eq("user.deactivated"), eq("RECEIVED"), eq("DUPLICATE"), eq(event), any());
    }

    @Test
    void handleEvent_userDeactivatedBlocksAndCancelsPendingEnrollments_userActivatedUnblocks() {
        Classroom classroom = new Classroom();
        classroom.setId(9L);
        classroom.setCourseId(100L);
        Enrollment pending = new Enrollment();
        pending.setId(5L);
        pending.setStudentId("u1");
        pending.setClassroom(classroom);
        pending.setStatus(EnrollmentStatus.PENDING_PAYMENT);

        SkilloraEvent deactivate = new SkilloraEvent("e2", "user.deactivated", Instant.now(), "user-service", Map.of("userId", "u1"));
        when(eventLogService.isAlreadyReceived("e2")).thenReturn(false);
        when(blockedUserRepository.existsById("u1")).thenReturn(false);
        when(enrollmentRepository.findByStudentIdAndStatus("u1", EnrollmentStatus.PENDING_PAYMENT))
                .thenReturn(List.of(pending));
        when(enrollmentRepository.saveAll(any())).thenReturn(List.of(pending));

        listener.handleEvent(deactivate);

        verify(blockedUserRepository).save(any(BlockedUser.class));
        assertThat(pending.getStatus()).isEqualTo(EnrollmentStatus.CANCELLED);
        ArgumentCaptor<ClasseDomainEvent> pubCaptor = ArgumentCaptor.forClass(ClasseDomainEvent.class);
        verify(applicationEventPublisher).publishEvent(pubCaptor.capture());
        assertThat(pubCaptor.getValue().routingKey()).isEqualTo("class.enrollment.cancelled");
        verify(eventLogService).logEvent(eq("e2"), eq("user.deactivated"), eq("RECEIVED"), eq("OK"), eq(deactivate), any());

        SkilloraEvent activate = new SkilloraEvent("e3", "user.activated", Instant.now(), "user-service", Map.of("userId", "u1"));
        when(eventLogService.isAlreadyReceived("e3")).thenReturn(false);
        when(blockedUserRepository.existsById("u1")).thenReturn(true);

        listener.handleEvent(activate);

        verify(blockedUserRepository).deleteById("u1");
    }

    @Test
    void handleEvent_processesPaymentSucceededFailedAndRefunded() {
        SkilloraEvent succeeded = new SkilloraEvent(
                "e4", "payment.succeeded", Instant.now(), "payment-service",
                Map.of("paymentId", "10", "enrollmentId", 5, "studentId", "u1", "amount", 150.0, "currency", "EUR"));
        when(eventLogService.isAlreadyReceived("e4")).thenReturn(false);
        listener.handleEvent(succeeded);
        verify(paymentEventService).process(any(PaymentSucceededEvent.class));

        SkilloraEvent failed = new SkilloraEvent(
                "e5", "payment.failed", Instant.now(), "payment-service",
                Map.of("paymentId", 11L, "enrollmentId", 6L, "studentId", "u1"));
        when(eventLogService.isAlreadyReceived("e5")).thenReturn(false);
        listener.handleEvent(failed);
        verify(paymentEventService).processFailureOrRefund("e5", 6L, "payment.failed");

        SkilloraEvent refunded = new SkilloraEvent(
                "e6", "payment.refunded", Instant.now(), "payment-service",
                Map.of("paymentId", 12L, "enrollmentId", 7L, "studentId", "u1"));
        when(eventLogService.isAlreadyReceived("e6")).thenReturn(false);
        listener.handleEvent(refunded);
        verify(paymentEventService).processFailureOrRefund("e6", 7L, "payment.refunded");
    }

    @Test
    void handleEvent_courseArchivedOrDeletedDeactivatesClassrooms() {
        Classroom c1 = new Classroom();
        c1.setId(1L);
        c1.setCourseId(50L);
        c1.setStatus(ClassroomStatus.ACTIVE);

        SkilloraEvent archived = new SkilloraEvent(
                "e7", "course.archived", Instant.now(), "course-service",
                Map.of("courseId", 50L, "teacherId", "t1", "title", "Java"));
        when(eventLogService.isAlreadyReceived("e7")).thenReturn(false);
        when(classroomRepository.findByCourseId(50L)).thenReturn(List.of(c1));

        listener.handleEvent(archived);

        assertThat(c1.getStatus()).isEqualTo(ClassroomStatus.INACTIVE);
        verify(classroomRepository).saveAll(List.of(c1));
    }
}
