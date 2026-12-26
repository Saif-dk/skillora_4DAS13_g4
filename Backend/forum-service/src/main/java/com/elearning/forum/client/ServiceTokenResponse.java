package com.elearning.forum.client;

public record ServiceTokenResponse(String accessToken, long expiresIn) {
}