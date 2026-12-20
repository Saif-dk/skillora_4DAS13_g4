package com.elearning.user.repository;

import com.elearning.user.model.ProcessedEvent;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ProcessedEventRepository extends MongoRepository<ProcessedEvent, String> {

    void deleteByEventIdAndConsumer(String eventId, String consumer);
}
