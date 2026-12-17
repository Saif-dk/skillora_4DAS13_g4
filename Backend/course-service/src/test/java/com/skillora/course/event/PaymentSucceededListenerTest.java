package com.skillora.course.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.skillora.course.domain.entity.BlockedUser;
import com.skillora.course.domain.entity.ProcessedEvent;
import com.skillora.course.repository.BlockedUserRepository;
import com.skillora.course.repository.CourseRepository;
import com.skillora.course.repository.ProcessedEventRepository;
import com.skillora.course.service.EventLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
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
    private ProcessedEventRepository processedEventRepository;

    @Mock
    private BlockedUserRepository blockedUserRepository;

    @Mock
    private CourseRepository courseRepository;

    @Mock
    private EventLogService eventLogService;

    private PaymentSucceededListener listener;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        listener = new PaymentSucceededListener(
                processedEventRepository,
                blockedUserRepository,
                courseRepository,
                eventLogService,
                objectMapper
        );
    }

    @Test
    void handlePaymentSucceededSavesProcessedEventIncrementsCountAndLogsOk() {
        SkilloraEvent event = new SkilloraEvent(
                "evt-pay-1",
                "payment.succeeded",
                Instant.parse("2026-11-24T10:00:00Z"),
                "payment-service",
                Map.of(
                        "eventId", "evt-pay-1",
                        "paymentId", 100L,
                        "enrollmentId", 200L,
                        "studentId", "student-300",
                        "courseId", 400L,
                        "amount", 49.90,
                        "currency", "EUR"
                ));
        when(eventLogService.isAlreadyReceived("evt-pay-1")).thenReturn(false);
        when(processedEventRepository.existsByEventId("evt-pay-1")).thenReturn(false);

        listener.handleEvent(event);

        ArgumentCaptor<ProcessedEvent> captor = ArgumentCaptor.forClass(ProcessedEvent.class);
        verify(processedEventRepository).save(captor.capture());
        assertThat(captor.getValue().getEventId()).isEqualTo("evt-pay-1");
        assertThat(captor.getValue().getEventType()).isEqualTo("PaymentSucceeded");
        verify(courseRepository).incrementEnrolledCount(400L);

        verify(eventLogService).record(
                eq("evt-pay-1"),
                eq("payment.succeeded"),
                eq(EventLogService.DIRECTION_RECEIVED),
                eq(EventLogService.STATUS_OK),
                eq(event),
                eq(event.occurredAt()));
    }

    @Test
    void handleClassEnrollmentActivatedIncrementsEnrolledCount() {
        SkilloraEvent event = new SkilloraEvent(
                "evt-enr-1",
                "class.enrollment.activated",
                Instant.parse("2026-11-24T10:05:00Z"),
                "classe-service",
                Map.of(
                        "enrollmentId", 15L,
                        "classId", 3L,
                        "courseId", 400L,
                        "studentId", "student-300"
                ));
        when(eventLogService.isAlreadyReceived("evt-enr-1")).thenReturn(false);

        listener.handleEvent(event);

        verify(courseRepository).incrementEnrolledCount(400L);
        verify(eventLogService).record(
                eq("evt-enr-1"),
                eq("class.enrollment.activated"),
                eq(EventLogService.DIRECTION_RECEIVED),
                eq(EventLogService.STATUS_OK),
                eq(event),
                eq(event.occurredAt()));
    }

    @Test
    void handleDuplicateEventRecordsDuplicateAndSkipsProcessing() {
        SkilloraEvent event = new SkilloraEvent(
                "evt-pay-dup",
                "payment.succeeded",
                Instant.parse("2026-11-24T10:00:00Z"),
                "payment-service",
                Map.of("paymentId", 100L));
        when(eventLogService.isAlreadyReceived("evt-pay-dup")).thenReturn(true);

        listener.handleEvent(event);

        verify(processedEventRepository, never()).save(any(ProcessedEvent.class));
        verify(blockedUserRepository, never()).save(any(BlockedUser.class));
        verify(courseRepository, never()).incrementEnrolledCount(any());
        verify(eventLogService).record(
                eq("evt-pay-dup"),
                eq("payment.succeeded"),
                eq(EventLogService.DIRECTION_RECEIVED),
                eq(EventLogService.STATUS_DUPLICATE),
                eq(event),
                eq(event.occurredAt()));
    }

    @Test
    void handleUserDeactivatedInsertsBlockedUser() {
        SkilloraEvent event = new SkilloraEvent(
                "evt-user-deact",
                "user.deactivated",
                Instant.now(),
                "user-service",
                Map.of("userId", "user-42", "email", "u@test.com", "adminId", "admin-1"));
        when(eventLogService.isAlreadyReceived("evt-user-deact")).thenReturn(false);
        when(blockedUserRepository.existsById("user-42")).thenReturn(false);

        listener.handleEvent(event);

        ArgumentCaptor<BlockedUser> captor = ArgumentCaptor.forClass(BlockedUser.class);
        verify(blockedUserRepository).save(captor.capture());
        assertThat(captor.getValue().getUserId()).isEqualTo("user-42");
        assertThat(captor.getValue().getReason()).isEqualTo("user.deactivated");
    }

    @Test
    void handleUserActivatedRemovesBlockedUser() {
        SkilloraEvent event = new SkilloraEvent(
                "evt-user-act",
                "user.activated",
                Instant.now(),
                "user-service",
                Map.of("userId", "user-42", "email", "u@test.com", "adminId", "admin-1"));
        when(eventLogService.isAlreadyReceived("evt-user-act")).thenReturn(false);

        listener.handleEvent(event);

        verify(blockedUserRepository).deleteById("user-42");
    }
}
