package tn.esprit.examen.event;

public record ExamenDomainEvent(String routingKey, Object payload) {
}
