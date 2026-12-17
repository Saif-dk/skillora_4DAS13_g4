package com.skillora.course.event;

public record CourseDomainEvent(String routingKey, Object payload) {
}
