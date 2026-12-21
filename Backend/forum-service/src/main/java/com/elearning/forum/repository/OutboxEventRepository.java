package com.elearning.forum.repository;

import com.elearning.forum.model.OutboxEvent;
import com.elearning.forum.model.OutboxStatus;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface OutboxEventRepository extends MongoRepository<OutboxEvent, String> {

    Optional<OutboxEvent> findFirstByStatusOrderByCreatedAtAsc(OutboxStatus status);
}
