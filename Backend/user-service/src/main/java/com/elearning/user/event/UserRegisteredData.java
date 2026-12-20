package com.elearning.user.event;

/**
 * Payload for UserRegistered event.
 * Strictly contains only userId, email, firstName, lastName, role (no password, hash, token, or secret).
 */
public record UserRegisteredData(
        String userId,
        String email,
        String firstName,
        String lastName,
        String role
) {
}

