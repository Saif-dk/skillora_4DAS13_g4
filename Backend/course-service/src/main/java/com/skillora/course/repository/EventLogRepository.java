package com.skillora.course.repository;

import com.skillora.course.domain.entity.EventLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventLogRepository extends JpaRepository<EventLog, String> {

    boolean existsByEventIdAndDirection(String eventId, String direction);

    Page<EventLog> findAllByOrderByProcessedAtDesc(Pageable pageable);

    Page<EventLog> findByDirectionOrderByProcessedAtDesc(String direction, Pageable pageable);

    Page<EventLog> findByRoutingKeyOrderByProcessedAtDesc(String routingKey, Pageable pageable);

    Page<EventLog> findByDirectionAndRoutingKeyOrderByProcessedAtDesc(String direction, String routingKey, Pageable pageable);
}
