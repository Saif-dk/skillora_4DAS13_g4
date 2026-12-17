package com.elearning.complaint.dto;

public record UserSummaryDto(
        String id,
        String fullName,
        String email,
        String role,
        String status
) {
}
