package com.elearning.user.service;

import com.elearning.user.config.ServiceClientProperties;
import com.elearning.user.dto.DeletionResponse;
import com.elearning.user.event.UserEventPublisher;
import com.elearning.user.exception.ForbiddenOperationException;
import com.elearning.user.exception.BadRequestException;
import com.elearning.user.model.Role;
import com.elearning.user.model.User;
import com.elearning.user.model.UserStatus;
import com.elearning.user.repository.RoleRepository;
import com.elearning.user.repository.UserRepository;
import com.elearning.user.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServiceDeletionTest {

    @Test
    void selfDeletionMovesUserToPendingAndDoesNotPhysicallyDelete() {
        UserRepository users = mock(UserRepository.class);
        RoleRepository roles = mock(RoleRepository.class);
        UserEventPublisher publisher = mock(UserEventPublisher.class);
        User user = User.builder()
                .id("u-1").roleId("r-student").status(UserStatus.ACTIVE).build();
        when(users.findById("u-1")).thenReturn(Optional.of(user));
        when(roles.findById("r-student")).thenReturn(Optional.of(
                Role.builder().id("r-student").name("STUDENT").build()));
        when(users.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(publisher.publishUserDeletionRequested(
                any(User.class), anyString(), anyString(), any())).thenReturn("event-1");

        AuthService service = new AuthService(
                users, roles, new BCryptPasswordEncoder(), mock(JwtService.class),
                publisher, new ServiceClientProperties());

        DeletionResponse response = service.deleteOwnAccount("u-1");

        assertEquals(UserStatus.DELETION_PENDING, user.getStatus());
        assertEquals(user.getDeletionRequestId(), response.deletionRequestId());
        verify(users, never()).delete(any(User.class));
        verify(publisher).publishUserDeletionRequested(
                any(User.class), anyString(), anyString(), any());
    }

    @Test
    void repeatedDeletionReturnsTheSameRequestWithoutDuplicateEvent() {
        UserRepository users = mock(UserRepository.class);
        RoleRepository roles = mock(RoleRepository.class);
        UserEventPublisher publisher = mock(UserEventPublisher.class);
        User user = User.builder()
                .id("u-1")
                .roleId("r-student")
                .status(UserStatus.DELETION_PENDING)
                .deletionRequestId("deletion-1")
                .build();
        when(users.findById("u-1")).thenReturn(Optional.of(user));
        when(roles.findById("r-student")).thenReturn(Optional.of(
                Role.builder().id("r-student").name("STUDENT").build()));

        AuthService service = new AuthService(
                users, roles, new BCryptPasswordEncoder(), mock(JwtService.class),
                publisher, new ServiceClientProperties());

        DeletionResponse response = service.deleteOwnAccount("u-1");

        assertEquals("deletion-1", response.deletionRequestId());
        verify(users, never()).save(any(User.class));
        verify(publisher, never()).publishUserDeletionRequested(
                any(User.class), anyString(), anyString(), any());
    }

    @Test
    void adminCannotDeleteOwnAccount() {
        UserRepository users = mock(UserRepository.class);
        RoleRepository roles = mock(RoleRepository.class);
        UserEventPublisher publisher = mock(UserEventPublisher.class);
        User admin = User.builder()
                .id("admin-1").roleId("r-admin").status(UserStatus.ACTIVE).build();
        when(users.findById("admin-1")).thenReturn(Optional.of(admin));
        when(roles.findById("r-admin")).thenReturn(Optional.of(
                Role.builder().id("r-admin").name("ADMIN").build()));

        AuthService service = new AuthService(
                users, roles, new BCryptPasswordEncoder(), mock(JwtService.class),
                publisher, new ServiceClientProperties());

        assertThrows(BadRequestException.class,
                () -> service.adminDeleteUser("admin-1", "admin-1"));
        verify(users, never()).save(any(User.class));
        verify(publisher, never()).publishUserDeletionRequested(
                any(User.class), anyString(), anyString(), any());
    }
}
