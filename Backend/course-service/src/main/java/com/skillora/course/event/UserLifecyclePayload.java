package com.skillora.course.event;

public record UserLifecyclePayload(
        String userId,
        String email,
        String adminId
) {
}
