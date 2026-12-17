package com.elearning.user.service;

import com.elearning.user.config.RabbitConfig;
import com.elearning.user.dto.AdminUpdateUserRequest;
import com.elearning.user.dto.AuthResponse;
import com.elearning.user.dto.ChangePasswordRequest;
import com.elearning.user.dto.LoginRequest;
import com.elearning.user.dto.MessageResponse;
import com.elearning.user.dto.PublicUserDto;
import com.elearning.user.dto.RegisterRequest;
import com.elearning.user.dto.UpdateProfileRequest;
import com.elearning.user.dto.UserResponse;
import com.elearning.user.dto.UserSummaryDto;
import com.elearning.user.event.UserLifecyclePayload;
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

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AuthService {

    private static final Set<String> VALID_ROLES = Set.of("STUDENT", "TEACHER", "ADMIN");

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final UserEventPublisher userEventPublisher;

    public AuthService(UserRepository userRepository,
                       RoleRepository roleRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       UserEventPublisher userEventPublisher) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.userEventPublisher = userEventPublisher;
    }

    public UserResponse register(RegisterRequest request) {
        String email = request.getEmail().trim().toLowerCase();
        String roleName = resolveRegisterRoleName(request.getRole());

        if (userRepository.existsByEmail(email)) {
            throw new EmailAlreadyUsedException(email);
        }

        Role role = roleRepository.findByName(roleName)
                .orElseThrow(() -> new BadRequestException("Role not found in database: " + roleName));

        Instant now = Instant.now();
        User user = User.builder()
                .firstName(request.getFirstName().trim())
                .lastName(request.getLastName().trim())
                .email(email)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .roleId(role.getId())
                .status(UserStatus.ACTIVE)
                .createdAt(now)
                .updatedAt(now)
                .build();

        return toUserResponse(userRepository.save(user), role.getName());
    }

    public AuthResponse login(LoginRequest request) {
        String email = request.getEmail().trim().toLowerCase();

        User user = userRepository.findByEmail(email)
                .orElseThrow(InvalidCredentialsException::new);

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }

        if (user.getStatus() == UserStatus.INACTIVE) {
            throw new ForbiddenOperationException("Compte désactivé, contactez l'administrateur");
        }

        String roleName = resolveUserRoleName(user);
        String token = jwtService.generateToken(user.getId(), user.getEmail(), roleName);

        return AuthResponse.builder()
                .token(token)
                .tokenType("Bearer")
                .user(toUserResponse(user, roleName))
                .build();
    }

    public UserResponse getUserById(String userId) {
        User user = findUserOrThrow(userId);
        return toUserResponse(user, resolveUserRoleName(user));
    }

    public UserSummaryDto getUserSummary(String targetUserId, String requesterUserId, boolean isAdmin) {
        if (!isAdmin && !targetUserId.equals(requesterUserId)) {
            throw new ForbiddenOperationException("Accès refusé : vous ne pouvez consulter que votre propre résumé");
        }
        User user = findUserOrThrow(targetUserId);
        String first = user.getFirstName() != null ? user.getFirstName().trim() : "";
        String last = user.getLastName() != null ? user.getLastName().trim() : "";
        String fullName = (first + " " + last).trim();
        return new UserSummaryDto(
                user.getId(),
                fullName,
                user.getEmail(),
                resolveUserRoleName(user),
                user.getStatus() != null ? user.getStatus().name() : UserStatus.ACTIVE.name()
        );
    }

    public PublicUserDto getPublicProfile(String targetUserId) {
        User user = findUserOrThrow(targetUserId);
        return new PublicUserDto(
                user.getId(),
                formatDisplayName(user.getFirstName(), user.getLastName()),
                resolveUserRoleName(user)
        );
    }

    private String formatDisplayName(String firstName, String lastName) {
        String first = firstName != null ? firstName.trim() : "";
        String last = lastName != null ? lastName.trim() : "";
        if (!first.isEmpty() && !last.isEmpty()) {
            return first + " " + Character.toUpperCase(last.charAt(0)) + ".";
        }
        if (!first.isEmpty()) {
            return first;
        }
        if (!last.isEmpty()) {
            return Character.toUpperCase(last.charAt(0)) + ".";
        }
        return "Utilisateur";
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

    public void deleteOwnAccount(String userId) {
        User user = findUserOrThrow(userId);
        String roleName = resolveUserRoleName(user);

        if ("ADMIN".equals(roleName)) {
            throw new ForbiddenOperationException("Un administrateur ne peut pas supprimer son propre compte");
        }

        userRepository.delete(user);
        userEventPublisher.publishUserEvent(
                RabbitConfig.ROUTING_USER_DELETED,
                new UserLifecyclePayload(user.getId(), user.getEmail(), null)
        );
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

    public UserResponse adminUpdateUser(String id, AdminUpdateUserRequest request) {
        String targetRoleName = resolveUpdatableRoleName(request.getRole());
        User user = findUserOrThrow(id);
        String currentRoleName = resolveUserRoleName(user);

        if ("ADMIN".equals(currentRoleName)) {
            throw new BadRequestException("On ne modifie pas le rôle d'un compte ADMIN");
        }

        Role newRole = roleRepository.findByName(targetRoleName)
                .orElseThrow(() -> new BadRequestException("Role not found in database: " + targetRoleName));

        user.setFirstName(request.getFirstName().trim());
        user.setLastName(request.getLastName().trim());
        user.setRoleId(newRole.getId());
        user.setUpdatedAt(Instant.now());

        return toUserResponse(userRepository.save(user), newRole.getName());
    }

    public UserResponse activateUser(String id) {
        return activateUser(id, null);
    }

    public UserResponse activateUser(String id, String currentAdminId) {
        User user = findUserOrThrow(id);
        if (user.getStatus() == UserStatus.ACTIVE) {
            throw new ConflictException("Ce compte utilisateur est déjà actif");
        }

        user.setStatus(UserStatus.ACTIVE);
        user.setUpdatedAt(Instant.now());
        User saved = userRepository.save(user);
        userEventPublisher.publishUserEvent(
                RabbitConfig.ROUTING_USER_ACTIVATED,
                new UserLifecyclePayload(saved.getId(), saved.getEmail(), currentAdminId)
        );
        return toUserResponse(saved, resolveUserRoleName(saved));
    }

    public UserResponse deactivateUser(String id, String currentAdminId) {
        User user = findUserOrThrow(id);

        if (id.equals(currentAdminId)) {
            throw new BadRequestException("Un administrateur ne peut pas se désactiver lui-même");
        }

        if ("ADMIN".equals(resolveUserRoleName(user))) {
            throw new BadRequestException("Impossible de désactiver un compte ADMIN");
        }

        if (user.getStatus() == UserStatus.INACTIVE) {
            throw new ConflictException("Ce compte utilisateur est déjà inactif");
        }

        user.setStatus(UserStatus.INACTIVE);
        user.setUpdatedAt(Instant.now());
        User saved = userRepository.save(user);
        userEventPublisher.publishUserEvent(
                RabbitConfig.ROUTING_USER_DEACTIVATED,
                new UserLifecyclePayload(saved.getId(), saved.getEmail(), currentAdminId)
        );
        return toUserResponse(saved, resolveUserRoleName(saved));
    }

    public void adminDeleteUser(String id, String currentAdminId) {
        User user = findUserOrThrow(id);

        if (id.equals(currentAdminId)) {
            throw new BadRequestException("Un administrateur ne peut pas supprimer son propre compte");
        }

        if ("ADMIN".equals(resolveUserRoleName(user))) {
            throw new BadRequestException("Impossible de supprimer un compte ADMIN");
        }

        userRepository.delete(user);
        userEventPublisher.publishUserEvent(
                RabbitConfig.ROUTING_USER_DELETED,
                new UserLifecyclePayload(user.getId(), user.getEmail(), currentAdminId)
        );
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
