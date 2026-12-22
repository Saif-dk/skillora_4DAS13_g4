package com.elearning.user.repository;

import com.elearning.user.model.OutboxEvent;
import com.elearning.user.model.OutboxStatus;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;
import java.util.List;

public interface OutboxEventRepository extends MongoRepository<OutboxEvent, String> {

    Optional<OutboxEvent> findFirstByStatusOrderByCreatedAtAsc(OutboxStatus status);

    List<OutboxEvent> findByResourceIdAndRoutingKey(String resourceId, String routingKey);
}
