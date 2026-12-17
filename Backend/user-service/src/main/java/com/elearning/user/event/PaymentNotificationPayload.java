package com.elearning.user.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PaymentNotificationPayload(
        Long paymentId,
        Long enrollmentId,
        String studentId,
        Long courseId,
        BigDecimal amount,
        String currency
) {
}
