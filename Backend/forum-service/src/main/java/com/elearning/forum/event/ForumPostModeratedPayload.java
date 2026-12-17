package com.elearning.forum.event;

public record ForumPostModeratedPayload(
        String postId,
        String authorId,
        String action
) {
}
