package tn.esprit.skillora.payment.messaging;

public record ClassePaymentSucceededEvent(
        String eventId,
        String eventType,
        String occurredAt,
        PaymentSucceededData data
) {
}
