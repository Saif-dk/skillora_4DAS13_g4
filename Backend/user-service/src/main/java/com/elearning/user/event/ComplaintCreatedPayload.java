package com.elearning.user.event;

public record ComplaintCreatedPayload(
        String complaintId,
        String reference,
        String studentId,
        String categoryName
) {
}
