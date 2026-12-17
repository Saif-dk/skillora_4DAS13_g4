package com.elearning.forum.event;

public record UserLifecyclePayload(String userId, String email, String adminId) {
}
