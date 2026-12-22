package com.elearning.user.event;

import com.elearning.user.config.ServiceClientProperties;
import com.elearning.user.dto.AdminUpdateUserRequest;
import com.elearning.user.dto.RegisterRequest;
import com.elearning.user.dto.UserResponse;
import com.elearning.user.model.OutboxEvent;
import com.elearning.user.model.OutboxStatus;
import com.elearning.user.model.Role;
import com.elearning.user.model.User;
import com.elearning.user.model.UserStatus;
import com.elearning.user.repository.OutboxEventRepository;
import com.elearning.user.repository.RoleRepository;
import com.elearning.user.repository.UserRepository;
import com.elearning.user.security.CorrelationIdFilter;
import com.elearning.user.security.JwtService;
import com.elearning.user.service.AuthService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.MDC;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.stream.StreamSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserEventPublisherTest {

    @Test
    void enqueuesUserRegisteredEnvelopeWithExactFieldsAndNoSecrets() throws Exception {
        OutboxEventRepository outboxRepo = mock(OutboxEventRepository.class);
        ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
        UserEventOutbox outbox = new UserEventOutbox(outboxRepo, mapper, true);
        UserEventPublisher publisher = new UserEventPublisher(outbox);

        User user = User.builder()
                .id("64f1a2b3c4d5e6f7a8b9c0d1")
                .firstName("Ali")
                .lastName("Ben Salah")
                .email("ali@esprit.tn")
                .passwordHash("$2a$10$SUPER_SECRET_HASH")
                .status(UserStatus.ACTIVE)
                .createdAt(Instant.parse("2026-12-20T10:00:00Z"))
                .build();

        MDC.put(CorrelationIdFilter.MDC_KEY, "corr-test-123");
        try {
            publisher.publishUserRegistered(user, "STUDENT");
        } finally {
            MDC.remove(CorrelationIdFilter.MDC_KEY);
        }

        ArgumentCaptor<OutboxEvent> captor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxRepo).save(captor.capture());

        OutboxEvent saved = captor.getValue();
        assertThat(saved.getId()).isNotBlank();
        assertThat(saved.getEventType()).isEqualTo("UserRegistered");
        assertThat(saved.getRoutingKey()).isEqualTo("user.registered");
        assertThat(saved.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(saved.getCorrelationId()).isEqualTo("corr-test-123");
        assertThat(saved.getAttempts()).isZero();

        String json = saved.getPayload();
        JsonNode root = mapper.readTree(json);
        assertThat(root.get("eventId").asText()).isEqualTo(saved.getId());
        assertThat(root.get("eventType").asText()).isEqualTo("UserRegistered");
        assertThat(root.get("eventVersion").asInt()).isEqualTo(1);
        assertThat(root.get("producer").asText()).isEqualTo("user-service");
        assertThat(root.get("correlationId").asText()).isEqualTo("corr-test-123");

        Set<String> dataFields = StreamSupport.stream(
                ((Iterable<String>) () -> root.get("data").fieldNames()).spliterator(), false)
                .collect(java.util.stream.Collectors.toSet());
        assertThat(dataFields).containsExactlyInAnyOrder("userId", "email", "firstName", "lastName", "role");

        assertThat(json).doesNotContain("password");
        assertThat(json).doesNotContain("passwordHash");
        assertThat(json).doesNotContain("SUPER_SECRET_HASH");
        assertThat(json).doesNotContain("token");
        assertThat(json).doesNotContain("secret");
    }

    @Test
    void doesNotWriteOutboxWhenEventsDisabled() {
        OutboxEventRepository outboxRepo = mock(OutboxEventRepository.class);
        UserEventOutbox outbox = new UserEventOutbox(outboxRepo, new ObjectMapper().findAndRegisterModules(), false);

        String eventId = outbox.enqueue("UserRegistered", "user.registered",
                new UserLifecycleData("u1", "ali@esprit.tn", "STUDENT"));

        assertThat(eventId).isNull();
        verify(outboxRepo, never()).save(any());
    }

    @Test
    void registerSucceedsEvenWhenEventPublisherThrows() {
        UserRepository userRepository = mock(UserRepository.class);
        RoleRepository roleRepository = mock(RoleRepository.class);
        UserEventPublisher publisher = mock(UserEventPublisher.class);
        Role studentRole = Role.builder().id("role-1").name("STUDENT").build();

        when(userRepository.existsByEmail("ali@esprit.tn")).thenReturn(false);
        when(roleRepository.findByName("STUDENT")).thenReturn(Optional.of(studentRole));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId("64f1a2b3c4d5e6f7a8b9c0d1");
            return u;
        });
        doThrow(new RuntimeException("Mongo outbox error")).when(publisher)
                .publishUserRegistered(any(User.class), eq("STUDENT"));

        AuthService authService = new AuthService(
                userRepository, roleRepository, new BCryptPasswordEncoder(),
                mock(JwtService.class), publisher, new ServiceClientProperties());

        UserResponse response = authService.register(
                new RegisterRequest("Ali", "Ben Salah", "ali@esprit.tn", "Password123!", "STUDENT"));

        assertThat(response.getId()).isEqualTo("64f1a2b3c4d5e6f7a8b9c0d1");
        verify(publisher).publishUserRegistered(any(User.class), eq("STUDENT"));
    }

    @Test
    void lifecycleMethodsPublishExpectedEventsAndRoleUpdateDoesNot() {
        UserRepository userRepository = mock(UserRepository.class);
        RoleRepository roleRepository = mock(RoleRepository.class);
        UserEventPublisher publisher = mock(UserEventPublisher.class);

        Role studentRole = Role.builder().id("r-student").name("STUDENT").build();
        Role teacherRole = Role.builder().id("r-teacher").name("TEACHER").build();
        User inactiveUser = User.builder().id("u-1").email("a@b.tn").firstName("A").lastName("B")
                .roleId("r-student").status(UserStatus.INACTIVE).build();
        User activeUser = User.builder().id("u-2").email("c@d.tn").firstName("C").lastName("D")
                .roleId("r-student").status(UserStatus.ACTIVE).build();

        when(roleRepository.findById("r-student")).thenReturn(Optional.of(studentRole));
        when(roleRepository.findById("r-teacher")).thenReturn(Optional.of(teacherRole));
        when(roleRepository.findByName("TEACHER")).thenReturn(Optional.of(teacherRole));
        when(userRepository.findById("u-1")).thenReturn(Optional.of(inactiveUser));
        when(userRepository.findById("u-2")).thenReturn(Optional.of(activeUser));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        AuthService authService = new AuthService(
                userRepository, roleRepository, new BCryptPasswordEncoder(),
                mock(JwtService.class), publisher, new ServiceClientProperties());

        authService.activateUser("u-1");
        verify(publisher).publishUserActivated(inactiveUser, "STUDENT");

        authService.deactivateUser("u-2", "admin-1");
        verify(publisher).publishUserDeactivated(activeUser, "STUDENT");

        authService.adminUpdateUser("u-2", new AdminUpdateUserRequest("C", "D", "TEACHER"));
        verify(publisher, never()).publishUserRegistered(any(), any());
        verify(publisher, never()).publishUserDeleted(any(), any());
        verify(publisher, never()).publishUserDeletionRequested(any(), any(), any(), any());

        authService.adminDeleteUser("u-2", "admin-1");
        verify(publisher).publishUserDeletionRequested(
                eq(activeUser),
                eq("TEACHER"),
                any(),
                any());
    }
}
