package com.elearning.user.event;

public record ComplaintReplyAddedPayload(
        String complaintId,
        String reference,
        String studentId,
        String replyAuthorId,
        String replyAuthorRole
) {
}
