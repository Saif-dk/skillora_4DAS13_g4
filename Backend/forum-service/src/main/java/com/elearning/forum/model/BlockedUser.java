package com.elearning.forum.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "blocked_users")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class BlockedUser {

    @Id
    private String userId;

    private String reason;

    private Instant blockedAt;
}
