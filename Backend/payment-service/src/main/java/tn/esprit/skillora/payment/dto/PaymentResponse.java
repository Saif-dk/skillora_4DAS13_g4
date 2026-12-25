
package tn.esprit.skillora.payment.dto;

import tn.esprit.skillora.payment.domain.Payment;
import tn.esprit.skillora.payment.domain.PaymentMethod;
import tn.esprit.skillora.payment.domain.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentResponse(
        Long id,
        String courseId,
        String courseTitle,
        String enrollmentId,
        String studentId,
        BigDecimal amount,
        BigDecimal refundedAmount,
        String currency,
        PaymentMethod paymentMethod,
        PaymentStatus status,
        String failureReason,
        Long invoiceId,
        Instant createdAt,
        Instant paymentDate
) {

    public static PaymentResponse of(Payment payment, Long invoiceId) {
        return new PaymentResponse(
                payment.getId(),
                payment.getCourseId(),
                payment.getCourseTitle(),
                payment.getEnrollmentId(),
                payment.getStudentId(),
                payment.getAmount(),
                payment.getRefundedAmount(),
                payment.getCurrency(),
                payment.getPaymentMethod(),
                payment.getStatus(),
                payment.getFailureReason(),
                invoiceId,
                payment.getCreatedAt(),
                payment.getPaymentDate()
        );
    }
}
