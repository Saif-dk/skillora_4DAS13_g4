package tn.esprit.classe.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.classe.model.OutboxEvent;

import java.util.List;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, String> {

    List<OutboxEvent> findTop50ByPublishedAtIsNullOrderByCreatedAtAsc();
}
