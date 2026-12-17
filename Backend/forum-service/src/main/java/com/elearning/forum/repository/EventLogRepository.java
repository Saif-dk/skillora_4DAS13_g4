package com.elearning.forum.repository;

import com.elearning.forum.model.EventLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface EventLogRepository extends MongoRepository<EventLog, String> {

    boolean existsByEventIdAndDirection(String eventId, String direction);

    Page<EventLog> findAllByOrderByProcessedAtDesc(Pageable pageable);

    Page<EventLog> findByDirectionOrderByProcessedAtDesc(String direction, Pageable pageable);

    Page<EventLog> findByRoutingKeyOrderByProcessedAtDesc(String routingKey, Pageable pageable);

    Page<EventLog> findByDirectionAndRoutingKeyOrderByProcessedAtDesc(String direction, String routingKey, Pageable pageable);
}
