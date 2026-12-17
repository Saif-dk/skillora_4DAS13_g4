package tn.esprit.classe.event;

public record ClasseDomainEvent(String routingKey, Object payload) {
}
