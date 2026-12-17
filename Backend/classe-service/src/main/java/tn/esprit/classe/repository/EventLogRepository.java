package tn.esprit.classe.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.classe.model.EventLog;

public interface EventLogRepository extends JpaRepository<EventLog, String> {

    boolean existsByEventIdAndDirection(String eventId, String direction);

    Page<EventLog> findByDirectionIgnoreCase(String direction, Pageable pageable);

    Page<EventLog> findByRoutingKeyIgnoreCase(String routingKey, Pageable pageable);

    Page<EventLog> findByDirectionIgnoreCaseAndRoutingKeyIgnoreCase(String direction, String routingKey, Pageable pageable);
}
