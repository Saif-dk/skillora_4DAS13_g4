package tn.esprit.skillora.payment.security;

public record AuthUser(
        String userId,
        String email,
        String role,
        String name
) {
}