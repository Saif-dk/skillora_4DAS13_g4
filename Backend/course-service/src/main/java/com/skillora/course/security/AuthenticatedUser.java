package com.skillora.course.security;

public record AuthenticatedUser(String userId, String email, String role) {
}
