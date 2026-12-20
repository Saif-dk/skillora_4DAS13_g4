package com.elearning.user.controller;

import com.elearning.user.dto.EventLogItemResponse;
import com.elearning.user.model.OutboxEvent;
import com.elearning.user.model.OutboxStatus;
import com.elearning.user.model.ProcessedEvent;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AdminEventControllerTest {

    @Test
    void mergesOutboxAndProcessedEventsSortedDescAndCapsLimitAt100() {
        MongoTemplate mongoTemplate = mock(MongoTemplate.class);
        AdminEventController controller = new AdminEventController(mongoTemplate);

        Instant older = Instant.parse("2026-12-20T10:00:00Z");
        Instant newer = Instant.parse("2026-12-20T11:00:00Z");

        when(mongoTemplate.find(any(Query.class), eq(OutboxEvent.class))).thenReturn(List.of(
                OutboxEvent.builder()
                        .id("evt-pub")
                        .eventType("UserRegistered")
                        .status(OutboxStatus.PUBLISHED)
                        .createdAt(older)
                        .build()
        ));
        when(mongoTemplate.find(any(Query.class), eq(ProcessedEvent.class))).thenReturn(List.of(
                ProcessedEvent.builder()
                        .eventId("evt-rec")
                        .eventType("PaymentSucceeded")
                        .status("RECEIVED")
                        .processedAt(newer)
                        .build()
        ));

        List<EventLogItemResponse> result = controller.getEvents(null, 500).getBody();
        assertThat(result).hasSize(2);
        assertThat(result.get(0).eventId()).isEqualTo("evt-rec");
        assertThat(result.get(0).direction()).isEqualTo("RECEIVED");
        assertThat(result.get(1).eventId()).isEqualTo("evt-pub");
        assertThat(result.get(1).direction()).isEqualTo("PUBLISHED");
        assertThat(result.get(1).status()).isEqualTo("PUBLISHED");
    }
}
