package tn.esprit.skillora.payment.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.esprit.skillora.payment.domain.BlockedUser;
import tn.esprit.skillora.payment.event.SkilloraEvent;
import tn.esprit.skillora.payment.repository.BlockedUserRepository;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserEventConsumerTest {

    @Mock
    private BlockedUserRepository blockedUserRepository;

    @Mock
    private EventLogService eventLogService;

    private UserEventConsumer consumer;

    @BeforeEach
    void setUp() {
        consumer = new UserEventConsumer(blockedUserRepository, eventLogService, new ObjectMapper());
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
}
