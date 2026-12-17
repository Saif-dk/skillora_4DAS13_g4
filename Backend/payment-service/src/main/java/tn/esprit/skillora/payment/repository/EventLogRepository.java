package tn.esprit.skillora.payment.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.skillora.payment.domain.EventLog;

public interface EventLogRepository extends JpaRepository<EventLog, String> {

    boolean existsByEventIdAndDirection(String eventId, String direction);

    Page<EventLog> findAllByOrderByProcessedAtDesc(Pageable pageable);

    Page<EventLog> findByDirectionOrderByProcessedAtDesc(String direction, Pageable pageable);

    Page<EventLog> findByRoutingKeyOrderByProcessedAtDesc(String routingKey, Pageable pageable);

    Page<EventLog> findByDirectionAndRoutingKeyOrderByProcessedAtDesc(String direction, String routingKey, Pageable pageable);
}
