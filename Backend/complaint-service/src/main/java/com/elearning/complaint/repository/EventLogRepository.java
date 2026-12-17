package com.elearning.complaint.repository;

import com.elearning.complaint.entity.EventLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventLogRepository extends JpaRepository<EventLog, String> {

    boolean existsByEventIdAndDirection(String eventId, String direction);

    Page<EventLog> findByDirectionIgnoreCase(String direction, Pageable pageable);

    Page<EventLog> findByRoutingKeyIgnoreCase(String routingKey, Pageable pageable);

    Page<EventLog> findByDirectionIgnoreCaseAndRoutingKeyIgnoreCase(String direction, String routingKey, Pageable pageable);
}
