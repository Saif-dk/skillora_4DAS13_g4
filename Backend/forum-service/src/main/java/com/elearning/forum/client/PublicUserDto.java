package com.elearning.forum.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PublicUserDto(
        String id,
        String displayName,
        String role
) {
}
