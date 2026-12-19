package tn.esprit.skillora.payment.security;

import java.util.UUID;

public final class CorrelationIdContext {

    private static final ThreadLocal<String> CURRENT = new ThreadLocal<>();

    private CorrelationIdContext() {
    }

    public static String currentOrNew() {
        String current = CURRENT.get();
        return current == null ? UUID.randomUUID().toString() : current;
    }

    static void set(String correlationId) {
        CURRENT.set(correlationId);
    }

    static void clear() {
        CURRENT.remove();
    }
}
