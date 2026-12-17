package tn.esprit.skillora.payment.event;

public record UserLifecyclePayload(String userId, String email, String adminId) {
}
