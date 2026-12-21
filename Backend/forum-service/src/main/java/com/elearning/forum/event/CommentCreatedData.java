package com.elearning.forum.event;

public record CommentCreatedData(
        String postId,
        String commentId,
        String postAuthorId,
        String commenterId
) {
}
