package com.elearning.user.repository;

import com.elearning.user.model.EventLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface EventLogRepository extends MongoRepository<EventLog, String> {

    boolean existsByEventIdAndDirection(String eventId, String direction);

    Page<EventLog> findByDirectionIgnoreCase(String direction, Pageable pageable);

    Page<EventLog> findByRoutingKeyIgnoreCase(String routingKey, Pageable pageable);

    Page<EventLog> findByDirectionIgnoreCaseAndRoutingKeyIgnoreCase(String direction, String routingKey, Pageable pageable);
}
