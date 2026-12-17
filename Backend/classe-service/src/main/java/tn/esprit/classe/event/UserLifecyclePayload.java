package tn.esprit.classe.event;

public record UserLifecyclePayload(
        String userId,
        String email,
        String adminId
) {
}
