package com.elearning.user.dto;

import com.elearning.user.model.UserStatus;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Asynchronous account-deletion request")
public record DeletionResponse(
        String deletionRequestId,
        String userId,
        UserStatus status,
        String message
) {
}
