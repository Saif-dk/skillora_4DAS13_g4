package tn.esprit.skillora.payment.security;

import org.springframework.security.access.AccessDeniedException;

import java.util.Locale;
import java.util.Objects;

public final class PaymentAccessPolicy {

    private PaymentAccessPolicy() {
    }

    public static void requireOwnerOrAdmin(String ownerId, AuthUser requester, String message) {
        if (requester == null
                || (!"ADMIN".equals(requester.role().toUpperCase(Locale.ROOT))
                && !Objects.equals(ownerId, requester.userId()))) {
            throw new AccessDeniedException(message);
        }
    }
}
