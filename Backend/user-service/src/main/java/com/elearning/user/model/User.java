package com.elearning.user.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "users")
public class User {

    @Id
    private String id;

    private String firstName;
    private String lastName;

    @Indexed(unique = true)
    private String email;

    @Indexed(unique = true, sparse = true)
    private String keycloakId;

    private String passwordHash;

    private String roleId;

    private UserStatus status;

    private String deletionRequestId;

    private Instant deletionRequestedAt;

    @Builder.Default
    private Set<String> deletionCompletedServices = new HashSet<>();

    private Instant deletionFinalizedAt;

    private Instant createdAt;
    private Instant updatedAt;
}
