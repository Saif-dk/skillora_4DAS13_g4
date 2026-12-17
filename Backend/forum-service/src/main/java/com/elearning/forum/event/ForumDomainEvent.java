package com.elearning.forum.event;

public record ForumDomainEvent(String routingKey, Object payload) {
}
