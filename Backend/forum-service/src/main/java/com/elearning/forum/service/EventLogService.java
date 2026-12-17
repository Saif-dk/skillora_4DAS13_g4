package com.elearning.forum.service;

import com.elearning.forum.model.EventLog;
import com.elearning.forum.repository.EventLogRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
@RequiredArgsConstructor
@Slf4j
public class EventLogService {

    public static final String DIRECTION_PUBLISHED = "PUBLISHED";
    public static final String DIRECTION_RECEIVED = "RECEIVED";
    public static final String STATUS_OK = "OK";
    public static final String STATUS_FAILED = "FAILED";
    public static final String STATUS_DUPLICATE = "DUPLICATE";

    private final EventLogRepository eventLogRepository;
    private final ObjectMapper objectMapper;

    public boolean isAlreadyReceived(String eventId) {
        return eventId != null && eventLogRepository.existsByEventIdAndDirection(eventId, DIRECTION_RECEIVED);
    }

    public EventLog record(String eventId, String routingKey, String direction,
                           String status, Object payload, Instant occurredAt) {
        String safeEventId = (eventId == null || eventId.isBlank()) ? "unknown" : eventId;
        String safeRoutingKey = (routingKey == null || routingKey.isBlank()) ? "unknown" : routingKey;
        EventLog entry = EventLog.of(
                safeEventId,
                safeRoutingKey,
                direction,
                status,
                serialize(payload),
                occurredAt
        );
        return eventLogRepository.save(entry);
    }

    public Page<EventLog> list(String direction, String routingKey, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), size > 0 ? Math.min(size, 100) : 20);
        boolean hasDirection = direction != null && !direction.isBlank();
        boolean hasRoutingKey = routingKey != null && !routingKey.isBlank();
        if (hasDirection && hasRoutingKey) {
            return eventLogRepository.findByDirectionAndRoutingKeyOrderByProcessedAtDesc(direction.trim(), routingKey.trim(), pageable);
        }
        if (hasDirection) {
            return eventLogRepository.findByDirectionOrderByProcessedAtDesc(direction.trim(), pageable);
        }
        if (hasRoutingKey) {
            return eventLogRepository.findByRoutingKeyOrderByProcessedAtDesc(routingKey.trim(), pageable);
        }
        return eventLogRepository.findAllByOrderByProcessedAtDesc(pageable);
    }

    private String serialize(Object payload) {
        if (payload == null) {
            return null;
        }
        if (payload instanceof String s) {
            return s;
        }
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            log.warn("Impossible de sérialiser le payload EventLog : {}", e.getMessage());
            return payload.toString();
        }
    }
}
