package com.elearning.user.event;

public record ComplaintStatusChangedPayload(
        String complaintId,
        String reference,
        String studentId,
        String oldStatus,
        String newStatus,
        String changedByAdminId
) {
}
