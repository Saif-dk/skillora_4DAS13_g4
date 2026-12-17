package com.elearning.complaint.service;

import com.elearning.complaint.entity.BlockedUser;
import com.elearning.complaint.event.SkilloraEvent;
import com.elearning.complaint.repository.BlockedUserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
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
    void handleUserEvent_logsDuplicateAndSkipsProcessing_whenEventIdAlreadyReceived() {
        SkilloraEvent event = new SkilloraEvent(
                "evt-1",
                "user.deactivated",
                Instant.now(),
                "user-service",
                Map.of("userId", "u1", "email", "u1@test.com")
        );
        when(eventLogService.isAlreadyReceived("evt-1")).thenReturn(true);

        consumer.handleUserEvent(event);

        verify(blockedUserRepository, never()).save(any());
        verify(blockedUserRepository, never()).deleteById(any());
        verify(eventLogService).logEvent(
                eq("evt-1"), eq("user.deactivated"), eq("RECEIVED"), eq("DUPLICATE"), eq(event), eq(event.occurredAt()));
    }

    @Test
    void handleUserEvent_insertsBlockedUser_onUserDeactivated() {
        SkilloraEvent event = new SkilloraEvent(
                "evt-2",
                "user.deactivated",
                Instant.now(),
                "user-service",
                Map.of("userId", "u1", "email", "u1@test.com", "adminId", "admin1")
        );
        when(eventLogService.isAlreadyReceived("evt-2")).thenReturn(false);
        when(blockedUserRepository.existsById("u1")).thenReturn(false);

        consumer.handleUserEvent(event);

        ArgumentCaptor<BlockedUser> captor = ArgumentCaptor.forClass(BlockedUser.class);
        verify(blockedUserRepository).save(captor.capture());
        assertThat(captor.getValue().getUserId()).isEqualTo("u1");
        assertThat(captor.getValue().getReason()).isEqualTo("user.deactivated");
        verify(eventLogService).logEvent(
                eq("evt-2"), eq("user.deactivated"), eq("RECEIVED"), eq("OK"), eq(event), eq(event.occurredAt()));
    }

    @Test
    void handleUserEvent_deletesBlockedUser_onUserActivated() {
        SkilloraEvent event = new SkilloraEvent(
                "evt-3",
                "user.activated",
                Instant.now(),
                "user-service",
                Map.of("userId", "u1", "email", "u1@test.com", "adminId", "admin1")
        );
        when(eventLogService.isAlreadyReceived("evt-3")).thenReturn(false);
        when(blockedUserRepository.existsById("u1")).thenReturn(true);

        consumer.handleUserEvent(event);

        verify(blockedUserRepository).deleteById("u1");
        verify(eventLogService).logEvent(
                eq("evt-3"), eq("user.activated"), eq("RECEIVED"), eq("OK"), eq(event), eq(event.occurredAt()));
    }
}
