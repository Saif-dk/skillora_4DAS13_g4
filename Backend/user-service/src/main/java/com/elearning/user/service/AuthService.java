package com.elearning.user.service;

import com.elearning.user.config.ServiceClientProperties;
import com.elearning.user.dto.AdminUpdateUserRequest;
import com.elearning.user.dto.AuthResponse;
import com.elearning.user.dto.ChangePasswordRequest;
import com.elearning.user.dto.DeletionResponse;
import com.elearning.user.dto.LoginRequest;
import com.elearning.user.dto.MessageResponse;
import com.elearning.user.dto.RegisterRequest;
import com.elearning.user.dto.ServiceTokenRequest;
import com.elearning.user.dto.ServiceTokenResponse;
import com.elearning.user.dto.UpdateProfileRequest;
import com.elearning.user.dto.UserResponse;
import com.elearning.user.event.UserEventPublisher;
import com.elearning.user.exception.BadRequestException;
import com.elearning.user.exception.ConflictException;
import com.elearning.user.exception.EmailAlreadyUsedException;
import com.elearning.user.exception.ForbiddenOperationException;
import com.elearning.user.exception.InvalidCredentialsException;
import com.elearning.user.exception.ResourceNotFoundException;
import com.elearning.user.model.Role;
import com.elearning.user.model.User;
import com.elearning.user.model.UserStatus;
import com.elearning.user.repository.RoleRepository;
import com.elearning.user.repository.UserRepository;
import com.elearning.user.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import com.elearning.user.keycloak.KeycloakClient;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class AuthService {

    private static final Set<String> VALID_ROLES = Set.of("STUDENT", "TEACHER", "ADMIN");

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final UserEventPublisher userEventPublisher;
    private final ServiceClientProperties serviceClientProperties;
    private final KeycloakClient keycloakClient ;
    public AuthService(UserRepository userRepository,
                       RoleRepository roleRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       UserEventPublisher userEventPublisher,
                       ServiceClientProperties serviceClientProperties,
                       KeycloakClient keycloakClient) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.userEventPublisher = userEventPublisher;
        this.serviceClientProperties = serviceClientProperties;
        this.keycloakClient = keycloakClient;
    }

    public UserResponse register(RegisterRequest request) {
        String email = request.getEmail().trim().toLowerCase();
        String roleName = resolveRegisterRoleName(request.getRole());

        if (userRepository.existsByEmail(email)) {
            throw new EmailAlreadyUsedException(email);
        }

        Role role = roleRepository.findByName(roleName)
                .orElseThrow(() -> new BadRequestException(
                        "Role not found in database: " + roleName));

        String keycloakId = keycloakClient.createUser(
                email,
                request.getFirstName().trim(),
                request.getLastName().trim()
        );

        try {
            keycloakClient.setUserPassword(keycloakId, request.getPassword());
            keycloakClient.assignRealmRole(keycloakId, roleName);

            Instant now = Instant.now();

            User user = User.builder()
                    .firstName(request.getFirstName().trim())
                    .lastName(request.getLastName().trim())
                    .email(email)
                    .keycloakId(keycloakId)
                    .roleId(role.getId())
                    .status(UserStatus.ACTIVE)
                    .createdAt(now)
                    .updatedAt(now)
                    .build();

            User saved = userRepository.save(user);

            try {
                userEventPublisher.publishUserRegistered(saved, role.getName());
            } catch (Exception ignored) {
                // Registration must succeed even if event publication fails.
            }

            return toUserResponse(saved, role.getName());

        } catch (Exception ex) {
            try {
                keycloakClient.deleteUser(keycloakId);
            } catch (Exception rollbackException) {
                ex.addSuppressed(rollbackException);
            }

            throw ex;
        }
    }

    public AuthResponse login(LoginRequest request) {
        String email = request.getEmail().trim().toLowerCase();

        User user = userRepository.findByEmail(email)
                .orElseThrow(InvalidCredentialsException::new);

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }

        if (user.getStatus() == UserStatus.INACTIVE
                || user.getStatus() == UserStatus.DELETION_PENDING) {
            throw new ForbiddenOperationException("Compte désactivé, contactez l'administrateur");
        }

        String roleName = resolveUserRoleName(user);
        String fullName = user.getFirstName() + " " + user.getLastName();

        String token = jwtService.generateToken(
                user.getId(),
                user.getEmail(),
                roleName,
                fullName
        );

        return AuthResponse.builder()
                .token(token)
                .tokenType("Bearer")
                .user(toUserResponse(user, roleName))
                .build();
    }
    public AuthResponse exchangeKeycloakToken(String userId) {
        User user = findUserOrThrow(userId);

        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new ForbiddenOperationException(
                    "Compte désactivé, contactez l'administrateur"
            );
        }

        String roleName = resolveUserRoleName(user);

        if ("UNKNOWN".equals(roleName)) {
            throw new ForbiddenOperationException(
                    "User role is not configured"
            );
        }

        String fullName = user.getFirstName() + " " + user.getLastName();

        String token = jwtService.generateToken(
                user.getId(),
                user.getEmail(),
                roleName,
                fullName
        );

        return AuthResponse.builder()
                .token(token)
                .tokenType("Bearer")
                .user(toUserResponse(user, roleName))
                .build();
    }

    public ServiceTokenResponse issueServiceToken(ServiceTokenRequest request) {
        ServiceClientProperties.ClientConfig client = serviceClientProperties.getClients().stream()
                .filter(c -> c.getClientId() != null && c.getClientId().equals(request.getClientId()))
                .filter(c -> c.getClientSecret() != null && !c.getClientSecret().isBlank())
                .filter(c -> MessageDigest.isEqual(
                        c.getClientSecret().getBytes(StandardCharsets.UTF_8),
                        request.getClientSecret().getBytes(StandardCharsets.UTF_8)))
                .findFirst()
                .orElseThrow(InvalidCredentialsException::new);

        long ttl = serviceClientProperties.getExpirationSeconds();
        List<String> audiences = (client.getAudiences() == null || client.getAudiences().isEmpty())
                ? List.of("skillora-payment-service", "skillora-classroom-service", "skillora-course-service")
                : client.getAudiences();
        String token = jwtService.generateServiceToken(client.getClientId(), audiences, client.getScope(), ttl);

        return ServiceTokenResponse.builder()
                .accessToken(token)
                .expiresIn(ttl)
                .tokenType("Bearer")
                .build();
    }

    public UserResponse getUserById(String userId) {
        User user = findUserOrThrow(userId);
        return toUserResponse(user, resolveUserRoleName(user));
    }

    public UserResponse updateProfile(String userId, UpdateProfileRequest request) {
        User user = findUserOrThrow(userId);
        user.setFirstName(request.getFirstName().trim());
        user.setLastName(request.getLastName().trim());
        user.setUpdatedAt(Instant.now());

        User saved = userRepository.save(user);
        return toUserResponse(saved, resolveUserRoleName(saved));
    }

    public MessageResponse changePassword(String userId, ChangePasswordRequest request) {
        User user = findUserOrThrow(userId);

        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new BadRequestException("L'ancien mot de passe est incorrect");
        }

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);

        return new MessageResponse("Mot de passe modifié avec succès");
    }

    public DeletionResponse deleteOwnAccount(String userId) {
        User user = findUserOrThrow(userId);
        String roleName = resolveUserRoleName(user);

        if ("ADMIN".equals(roleName)) {
            throw new ForbiddenOperationException("Un administrateur ne peut pas supprimer son propre compte");
        }

        if (user.getStatus() == UserStatus.DELETION_PENDING
                && user.getDeletionRequestId() != null) {
            return new DeletionResponse(
                    user.getDeletionRequestId(),
                    user.getId(),
                    UserStatus.DELETION_PENDING,
                    "Account deletion is already pending");
        }

        Instant requestTime = Instant.now();
        String deletionRequestId = UUID.randomUUID().toString();
        user.setStatus(UserStatus.DELETION_PENDING);
        user.setDeletionRequestId(deletionRequestId);
        user.setDeletionRequestedAt(requestTime);
        user.setUpdatedAt(requestTime);
        User pending = userRepository.save(user);

        userEventPublisher.publishUserDeletionRequested(
                pending, roleName, deletionRequestId, requestTime);

        return new DeletionResponse(
                deletionRequestId,
                pending.getId(),
                UserStatus.DELETION_PENDING,
                "Account deletion request accepted");
    }

    public List<UserResponse> getAllUsers(String roleFilter, String statusFilter, String query) {
        String normalizedRole = normalizeRoleFilter(roleFilter);
        UserStatus parsedStatus = parseStatusFilter(statusFilter);
        String normalizedQuery = (query != null && !query.isBlank()) ? query.trim().toLowerCase() : null;

        Map<String, String> roleNamesById = roleRepository.findAll().stream()
                .collect(Collectors.toMap(Role::getId, Role::getName, (a, b) -> a));

        return userRepository.findAll().stream()
                .map(user -> toUserResponse(user, roleNamesById.getOrDefault(user.getRoleId(), "UNKNOWN")))
                .filter(resp -> normalizedRole == null || normalizedRole.equals(resp.getRole()))
                .filter(resp -> parsedStatus == null || parsedStatus.name().equals(resp.getStatus()))
                .filter(resp -> matchesQuery(resp, normalizedQuery))
                .collect(Collectors.toList());
    }

    public UserResponse adminUpdateUser(
            String id,
            AdminUpdateUserRequest request
    ) {
        String targetRoleName = resolveUpdatableRoleName(request.getRole());
        User user = findUserOrThrow(id);
        String currentRoleName = resolveUserRoleName(user);

        if ("ADMIN".equals(currentRoleName)) {
            throw new BadRequestException(
                    "On ne modifie pas le rôle d'un compte ADMIN"
            );
        }

        Role newRole = roleRepository.findByName(targetRoleName)
                .orElseThrow(() -> new BadRequestException(
                        "Role not found in database: " + targetRoleName
                ));

        if (user.getKeycloakId() == null || user.getKeycloakId().isBlank()) {
            throw new IllegalStateException(
                    "User has no linked Keycloak account: " + id
            );
        }

        if (!currentRoleName.equals(targetRoleName)) {
            keycloakClient.assignRealmRole(
                    user.getKeycloakId(),
                    targetRoleName
            );

            keycloakClient.removeRealmRole(
                    user.getKeycloakId(),
                    currentRoleName
            );
        }

        user.setFirstName(request.getFirstName().trim());
        user.setLastName(request.getLastName().trim());
        user.setRoleId(newRole.getId());
        user.setUpdatedAt(Instant.now());

        return toUserResponse(userRepository.save(user), newRole.getName());
    }

    public UserResponse activateUser(String id) {
        User user = findUserOrThrow(id);

        if (user.getStatus() == UserStatus.ACTIVE) {
            throw new ConflictException(
                    "Ce compte utilisateur est déjà actif"
            );
        }

        if (user.getKeycloakId() == null || user.getKeycloakId().isBlank()) {
            throw new IllegalStateException(
                    "User has no linked Keycloak account: " + id
            );
        }

        keycloakClient.setUserEnabled(user.getKeycloakId(), true);

        user.setStatus(UserStatus.ACTIVE);
        user.setUpdatedAt(Instant.now());

        User saved = userRepository.save(user);
        String roleName = resolveUserRoleName(saved);

        try {
            userEventPublisher.publishUserActivated(saved, roleName);
        } catch (Exception ignored) {
            // Activation must succeed even if event enqueue throws unexpectedly.
        }

        return toUserResponse(saved, roleName);
    }
    public UserResponse deactivateUser(String id, String currentAdminId) {
        User user = findUserOrThrow(id);

        if (id.equals(currentAdminId)) {
            throw new BadRequestException(
                    "Un administrateur ne peut pas se désactiver lui-même"
            );
        }

        String roleName = resolveUserRoleName(user);

        if ("ADMIN".equals(roleName)) {
            throw new BadRequestException(
                    "Impossible de désactiver un compte ADMIN"
            );
        }

        if (user.getStatus() == UserStatus.INACTIVE) {
            throw new ConflictException(
                    "Ce compte utilisateur est déjà inactif"
            );
        }

        if (user.getKeycloakId() == null || user.getKeycloakId().isBlank()) {
            throw new IllegalStateException(
                    "User has no linked Keycloak account: " + id
            );
        }

        keycloakClient.setUserEnabled(user.getKeycloakId(), false);

        user.setStatus(UserStatus.INACTIVE);
        user.setUpdatedAt(Instant.now());

        User saved = userRepository.save(user);

        try {
            userEventPublisher.publishUserDeactivated(saved, roleName);
        } catch (Exception ignored) {
            // Deactivation must succeed even if event enqueue throws unexpectedly.
        }

        return toUserResponse(saved, roleName);
    }

    public DeletionResponse adminDeleteUser(String id, String currentAdminId) {
        User user = findUserOrThrow(id);

        if (id.equals(currentAdminId)) {
            throw new BadRequestException("Un administrateur ne peut pas supprimer son propre compte");
        }

        String roleName = resolveUserRoleName(user);
        if ("ADMIN".equals(roleName)) {
            throw new BadRequestException("Impossible de supprimer un compte ADMIN");
        }

        if (user.getStatus() == UserStatus.DELETION_PENDING
                && user.getDeletionRequestId() != null) {
            return new DeletionResponse(
                    user.getDeletionRequestId(),
                    user.getId(),
                    UserStatus.DELETION_PENDING,
                    "Account deletion is already pending");
        }

        Instant requestTime = Instant.now();
        String deletionRequestId = UUID.randomUUID().toString();
        user.setStatus(UserStatus.DELETION_PENDING);
        user.setDeletionRequestId(deletionRequestId);
        user.setDeletionRequestedAt(requestTime);
        user.setUpdatedAt(requestTime);
        User pending = userRepository.save(user);

        userEventPublisher.publishUserDeletionRequested(
                pending, roleName, deletionRequestId, requestTime);

        return new DeletionResponse(
                deletionRequestId,
                pending.getId(),
                UserStatus.DELETION_PENDING,
                "Account deletion request accepted");
    }

    private User findUserOrThrow(String userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
    }

    private String resolveUserRoleName(User user) {
        if (user.getRoleId() == null) {
            return "UNKNOWN";
        }
        return roleRepository.findById(user.getRoleId())
                .map(Role::getName)
                .orElse("UNKNOWN");
    }

    private String resolveRegisterRoleName(String rawRole) {
        if (rawRole == null || rawRole.trim().isEmpty()) {
            return "STUDENT";
        }
        String roleName = rawRole.trim().toUpperCase();
        if ("ADMIN".equals(roleName)) {
            throw new BadRequestException("Cannot register with role ADMIN");
        }
        if (!"STUDENT".equals(roleName) && !"TEACHER".equals(roleName)) {
            throw new BadRequestException("Invalid role: " + roleName + ". Allowed values: STUDENT, TEACHER");
        }
        return roleName;
    }

    private String resolveUpdatableRoleName(String rawRole) {
        String roleName = rawRole.trim().toUpperCase();
        if (!"STUDENT".equals(roleName) && !"TEACHER".equals(roleName)) {
            throw new BadRequestException("Invalid role: " + roleName + ". Allowed values: STUDENT, TEACHER");
        }
        return roleName;
    }

    private String normalizeRoleFilter(String roleFilter) {
        if (roleFilter == null || roleFilter.isBlank()) {
            return null;
        }
        String normalized = roleFilter.trim().toUpperCase();
        if (!VALID_ROLES.contains(normalized)) {
            throw new BadRequestException("Invalid role filter: " + roleFilter + ". Allowed values: STUDENT, TEACHER, ADMIN");
        }
        return normalized;
    }

    private UserStatus parseStatusFilter(String statusFilter) {
        if (statusFilter == null || statusFilter.isBlank()) {
            return null;
        }
        try {
            return UserStatus.valueOf(statusFilter.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Invalid status filter: " + statusFilter + ". Allowed values: ACTIVE, INACTIVE");
        }
    }

    private boolean matchesQuery(UserResponse user, String normalizedQuery) {
        if (normalizedQuery == null) {
            return true;
        }
        return (user.getFirstName() != null && user.getFirstName().toLowerCase().contains(normalizedQuery))
                || (user.getLastName() != null && user.getLastName().toLowerCase().contains(normalizedQuery))
                || (user.getEmail() != null && user.getEmail().toLowerCase().contains(normalizedQuery));
    }

    private UserResponse toUserResponse(User user, String roleName) {
        return UserResponse.builder()
                .id(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .email(user.getEmail())
                .role(roleName)
                .status(user.getStatus() != null ? user.getStatus().name() : UserStatus.ACTIVE.name())
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .build();
    }
}
