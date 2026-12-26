package com.elearning.complaint.client;

public record ServiceTokenResponse(
        String accessToken,
        long expiresIn,
        String tokenType
) {
}