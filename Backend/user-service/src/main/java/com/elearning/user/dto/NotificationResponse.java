package com.elearning.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(description = "Notification utilisateur générée suite à un événement de réclamation")
public record NotificationResponse(
        String id,
        String userId,
        String type,
        String message,
        String reference,
        boolean read,
        Instant createdAt
) {
}
