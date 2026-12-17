package tn.esprit.skillora.payment.event;

public record PaymentDomainEvent(String routingKey, Object payload) {
}
