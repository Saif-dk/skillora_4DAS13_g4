package com.elearning.user.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "processed_events")
@CompoundIndex(name = "uq_processed_event_consumer", def = "{'eventId': 1, 'consumer': 1}", unique = true)
public class ProcessedEvent {

    @Id
    private String id;

    private String eventId;
    private String eventType;
    private String consumer;
    private String status; // RECEIVED, IGNORED
    private Instant processedAt;
}
