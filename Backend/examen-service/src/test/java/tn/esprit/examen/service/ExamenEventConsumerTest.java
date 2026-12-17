package tn.esprit.examen.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.esprit.examen.event.SkilloraEvent;
import tn.esprit.examen.model.BlockedUser;
import tn.esprit.examen.model.Examen;
import tn.esprit.examen.model.StatutExamen;
import tn.esprit.examen.repository.BlockedUserRepository;
import tn.esprit.examen.repository.ExamenRepository;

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
class ExamenEventConsumerTest {

    @Mock
    private BlockedUserRepository blockedUserRepository;

    @Mock
    private ExamenRepository examenRepository;

    @Mock
    private EventLogService eventLogService;

    private ExamenEventConsumer consumer;

    @BeforeEach
    void setUp() {
        consumer = new ExamenEventConsumer(blockedUserRepository, examenRepository, eventLogService, new ObjectMapper());
    }

    @Test
    void handleDuplicateEventRecordsDuplicateAndSkips() {
        SkilloraEvent event = new SkilloraEvent(
                "evt-dup",
                "user.deactivated",
                Instant.now(),
                "user-service",
                Map.of("userId", "u1"));
        when(eventLogService.isAlreadyReceived("evt-dup")).thenReturn(true);

        consumer.handleEvent(event);

        verify(blockedUserRepository, never()).save(any());
        verify(eventLogService).record(
                eq("evt-dup"),
                eq("user.deactivated"),
                eq(EventLogService.DIRECTION_RECEIVED),
                eq(EventLogService.STATUS_DUPLICATE),
                eq(event),
                any());
    }

    @Test
    void handleUserDeactivatedAndActivatedUpdatesBlockedUsers() {
        SkilloraEvent deactivate = new SkilloraEvent(
                "evt-1",
                "user.deactivated",
                Instant.now(),
                "user-service",
                Map.of("userId", "u1", "email", "u1@test.com", "adminId", "admin-1"));
        when(eventLogService.isAlreadyReceived("evt-1")).thenReturn(false);
        when(blockedUserRepository.existsById("u1")).thenReturn(false);

        consumer.handleEvent(deactivate);

        ArgumentCaptor<BlockedUser> captor = ArgumentCaptor.forClass(BlockedUser.class);
        verify(blockedUserRepository).save(captor.capture());
        assertThat(captor.getValue().getUserId()).isEqualTo("u1");
        assertThat(captor.getValue().getReason()).isEqualTo("user.deactivated");

        SkilloraEvent activate = new SkilloraEvent(
                "evt-2",
                "user.activated",
                Instant.now(),
                "user-service",
                Map.of("userId", "u1", "email", "u1@test.com", "adminId", "admin-1"));
        when(eventLogService.isAlreadyReceived("evt-2")).thenReturn(false);

        consumer.handleEvent(activate);

        verify(blockedUserRepository).deleteById("u1");
    }

    @Test
    void handleCourseArchivedOrDeletedDisablesCourseExamens() {
        Examen ex = Examen.builder().id("ex-1").courseId("42").statut(StatutExamen.PUBLIE).build();
        SkilloraEvent event = new SkilloraEvent(
                "evt-course-arch",
                "course.archived",
                Instant.now(),
                "course-service",
                Map.of("courseId", 42L, "teacherId", "t-1", "title", "Java"));
        when(eventLogService.isAlreadyReceived("evt-course-arch")).thenReturn(false);
        when(examenRepository.findByCourseId("42")).thenReturn(List.of(ex));

        consumer.handleEvent(event);

        assertThat(ex.getStatut()).isEqualTo(StatutExamen.DESACTIVE);
        verify(examenRepository).saveAll(List.of(ex));
        verify(eventLogService).record(
                eq("evt-course-arch"),
                eq("course.archived"),
                eq(EventLogService.DIRECTION_RECEIVED),
                eq(EventLogService.STATUS_OK),
                eq(event),
                any());
    }
}
