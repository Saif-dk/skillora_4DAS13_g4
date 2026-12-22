package tn.esprit.examen.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import tn.esprit.examen.model.ProcessedEvent;

import java.util.Optional;

public interface ProcessedEventRepository extends MongoRepository<ProcessedEvent, String> {
    Optional<ProcessedEvent> findByEventIdAndConsumer(String eventId, String consumer);
}
