package com.elearning.complaint.event;

public record ComplaintCreatedPayload(
        String complaintId,
        String reference,
        String studentId,
        String categoryName
) {
}
