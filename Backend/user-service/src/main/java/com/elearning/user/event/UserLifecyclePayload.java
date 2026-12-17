package com.elearning.user.event;

public record UserLifecyclePayload(
        String userId,
        String email,
        String adminId
) {
}
