package com.elearning.forum.dto;

import com.elearning.forum.client.PublicUserDto;

import java.time.Instant;

public record PostResponse(
        String id,
        String title,
        String content,
        String categoryId,
        String categoryName,
        String authorId,
        String authorEmail,
        String authorRole,
        PublicUserDto author,
        boolean authorAvailable,
        boolean pinned,
        boolean locked,
        int likesCount,
        boolean likedByMe,
        int commentCount,
        Instant createdAt,
        Instant updatedAt
) {
    public PostResponse(
            String id,
            String title,
            String content,
            String categoryId,
            String categoryName,
            String authorId,
            String authorEmail,
            String authorRole,
            boolean pinned,
            boolean locked,
            int likesCount,
            boolean likedByMe,
            int commentCount,
            Instant createdAt,
            Instant updatedAt
    ) {
        this(
                id, title, content, categoryId, categoryName,
                authorId, authorEmail, authorRole, null, false,
                pinned, locked, likesCount, likedByMe, commentCount, createdAt, updatedAt
        );
    }
}
