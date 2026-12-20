package com.elearning.user.event;

/**
 * Payload for UserActivated, UserDeactivated, and UserDeleted events.
 * Contains strictly userId, email, role (no password, hash, token, or secret).
 */
public record UserLifecycleData(
        String userId,
        String email,
        String role
) {
}
