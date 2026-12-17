package com.elearning.user.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ForumNotificationPayload(
        String postId,
        String authorId,
        String categoryId,
        String action
) {
}
