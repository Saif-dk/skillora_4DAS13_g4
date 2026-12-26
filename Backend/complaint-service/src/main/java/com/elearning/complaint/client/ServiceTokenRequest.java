package com.elearning.complaint.client;

public record ServiceTokenRequest(
        String clientId,
        String clientSecret
) {
}
