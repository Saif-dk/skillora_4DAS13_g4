package tn.esprit.skillora.payment.client;

public record PaymentCheckResponse(
        boolean exists,
        boolean ownedByStudent,
        String status,
        String courseId,
        String classId,
        boolean payable
) {
}
