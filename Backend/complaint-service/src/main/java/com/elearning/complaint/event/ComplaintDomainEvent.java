package com.elearning.complaint.event;

public record ComplaintDomainEvent(String routingKey, Object payload) {
}
