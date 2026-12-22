package tn.esprit.examen.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "processed_events")
@CompoundIndex(name = "uniq_event_consumer", def = "{'eventId': 1, 'consumer': 1}", unique = true)
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProcessedEvent {
    @Id
    private String id;
    private String eventId;
    private String consumer;
    private Instant processedAt;
}
