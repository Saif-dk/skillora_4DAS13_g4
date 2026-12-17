package com.elearning.user.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ExamNotificationPayload(
        String examId,
        String examenId,
        String studentId,
        String courseId,
        Double score,
        Double maxScore,
        Boolean passed
) {
}
