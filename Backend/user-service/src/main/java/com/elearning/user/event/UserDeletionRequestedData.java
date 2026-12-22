package com.elearning.user.event;

import java.time.Instant;

public record UserDeletionRequestedData(
        String userId,
        String role,
        String deletionRequestId,
        Instant requestTime
) {
}
