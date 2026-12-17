package com.elearning.complaint.event;

public record UserLifecyclePayload(
        String userId,
        String email,
        String adminId
) {
}
