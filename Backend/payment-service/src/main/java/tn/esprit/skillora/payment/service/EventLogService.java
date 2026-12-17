package tn.esprit.skillora.payment.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.skillora.payment.domain.EventLog;
import tn.esprit.skillora.payment.repository.EventLogRepository;

import java.time.Instant;

@Service
public class EventLogService {

    private static final Logger log = LoggerFactory.getLogger(EventLogService.class);

    public static final String DIRECTION_PUBLISHED = "PUBLISHED";
    public static final String DIRECTION_RECEIVED = "RECEIVED";
    public static final String STATUS_OK = "OK";
    public static final String STATUS_FAILED = "FAILED";
    public static final String STATUS_DUPLICATE = "DUPLICATE";

    private final EventLogRepository eventLogRepository;
    private final ObjectMapper objectMapper;

    public EventLogService(EventLogRepository eventLogRepository, ObjectMapper objectMapper) {
        this.eventLogRepository = eventLogRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public boolean isAlreadyReceived(String eventId) {
        return eventId != null && eventLogRepository.existsByEventIdAndDirection(eventId, DIRECTION_RECEIVED);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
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

    @Transactional(readOnly = true)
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
