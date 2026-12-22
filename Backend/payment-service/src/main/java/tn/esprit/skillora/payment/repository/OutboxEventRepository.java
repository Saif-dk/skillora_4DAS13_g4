package tn.esprit.skillora.payment.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.esprit.skillora.payment.domain.OutboxEvent;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select event from OutboxEvent event "
            + "where event.publishedAt is null and event.nextAttemptAt <= :now "
            + "order by event.createdAt")
    List<OutboxEvent> findDueForUpdate(@Param("now") Instant now, Pageable pageable);

    Optional<OutboxEvent> findFirstByPublishedAtIsNullOrderByCreatedAtAsc();
}
