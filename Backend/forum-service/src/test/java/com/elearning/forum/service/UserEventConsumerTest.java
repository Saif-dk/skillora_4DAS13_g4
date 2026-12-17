package com.elearning.forum.service;

import com.elearning.forum.event.SkilloraEvent;
import com.elearning.forum.model.BlockedUser;
import com.elearning.forum.model.Post;
import com.elearning.forum.repository.BlockedUserRepository;
import com.elearning.forum.repository.PostRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
class UserEventConsumerTest {

    @Mock
    private BlockedUserRepository blockedUserRepository;

    @Mock
    private PostRepository postRepository;

    @Mock
    private EventLogService eventLogService;

    private UserEventConsumer consumer;

    @BeforeEach
    void setUp() {
        consumer = new UserEventConsumer(blockedUserRepository, postRepository, eventLogService, new ObjectMapper());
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
        verify(postRepository, never()).saveAll(any());
        verify(eventLogService).record(
                eq("evt-dup"),
                eq("user.deactivated"),
                eq(EventLogService.DIRECTION_RECEIVED),
                eq(EventLogService.STATUS_DUPLICATE),
                eq(event),
                any());
    }

    @Test
    void handleUserDeactivatedAndActivatedUpdatesBlockedUsersAndPostVisibility() {
        Post post = Post.builder().id("p1").authorId("u1").hidden(false).build();
        when(postRepository.findByAuthorId("u1")).thenReturn(List.of(post));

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
        assertThat(post.isHidden()).isTrue();
        verify(postRepository).saveAll(List.of(post));

        SkilloraEvent activate = new SkilloraEvent(
                "evt-2",
                "user.activated",
                Instant.now(),
                "user-service",
                Map.of("userId", "u1", "email", "u1@test.com", "adminId", "admin-1"));
        when(eventLogService.isAlreadyReceived("evt-2")).thenReturn(false);

        consumer.handleEvent(activate);

        verify(blockedUserRepository).deleteById("u1");
        assertThat(post.isHidden()).isFalse();
    }
}
