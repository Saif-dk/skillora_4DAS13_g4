package com.elearning.forum.event;

public record ForumPostCreatedPayload(
        String postId,
        String authorId,
        String categoryId
) {
}
