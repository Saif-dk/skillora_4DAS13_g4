package com.elearning.user.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "event_log")
public class EventLog {

    @Id
    private String id;

    @Indexed
    private String eventId;

    private String routingKey;

    private String direction;

    private String status;

    private String payload;

    private Instant occurredAt;

    private Instant processedAt;
}
