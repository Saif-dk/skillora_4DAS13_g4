package com.elearning.user.service;

import com.elearning.user.dto.PublicUserDto;
import com.elearning.user.dto.UserSummaryDto;
import com.elearning.user.exception.ForbiddenOperationException;
import com.elearning.user.model.Role;
import com.elearning.user.model.User;
import com.elearning.user.model.UserStatus;
import com.elearning.user.repository.RoleRepository;
import com.elearning.user.repository.UserRepository;
import com.elearning.user.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceSummaryTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtService jwtService;
    @Mock
    private UserEventPublisher userEventPublisher;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, roleRepository, passwordEncoder, jwtService, userEventPublisher);
    }

    @Test
    void getUserSummary_returnsSummaryForSelf() {
        User user = User.builder()
                .id("u1")
                .firstName("Yassine")
                .lastName("Ben Ali")
                .email("etu@test.com")
                .passwordHash("$2a$10$secret")
                .roleId("r1")
                .status(UserStatus.ACTIVE)
                .build();
        when(userRepository.findById("u1")).thenReturn(Optional.of(user));
        when(roleRepository.findById("r1")).thenReturn(Optional.of(Role.builder().id("r1").name("STUDENT").build()));

        UserSummaryDto summary = authService.getUserSummary("u1", "u1", false);

        assertThat(summary.id()).isEqualTo("u1");
        assertThat(summary.fullName()).isEqualTo("Yassine Ben Ali");
        assertThat(summary.email()).isEqualTo("etu@test.com");
        assertThat(summary.role()).isEqualTo("STUDENT");
        assertThat(summary.status()).isEqualTo("ACTIVE");
    }

    @Test
    void getUserSummary_throwsForbiddenForOtherNonAdminUser() {
        assertThatThrownBy(() -> authService.getUserSummary("u2", "u1", false))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void getPublicProfile_formatsInitialAndOmitsEmailAndStatus() {
        User user = User.builder()
                .id("u1")
                .firstName("Yassine")
                .lastName("Ben Ali")
                .email("etu@test.com")
                .passwordHash("$2a$10$secret")
                .roleId("r1")
                .status(UserStatus.ACTIVE)
                .build();
        when(userRepository.findById("u1")).thenReturn(Optional.of(user));
        when(roleRepository.findById("r1")).thenReturn(Optional.of(Role.builder().id("r1").name("STUDENT").build()));

        PublicUserDto pub = authService.getPublicProfile("u1");

        assertThat(pub.id()).isEqualTo("u1");
        assertThat(pub.displayName()).isEqualTo("Yassine B.");
        assertThat(pub.role()).isEqualTo("STUDENT");
    }
}
