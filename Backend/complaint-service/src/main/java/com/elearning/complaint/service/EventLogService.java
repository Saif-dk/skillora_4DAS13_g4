package com.elearning.complaint.service;

import com.elearning.complaint.entity.EventLog;
import com.elearning.complaint.repository.EventLogRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Instant;

@Service
public class EventLogService {

    private final EventLogRepository eventLogRepository;
    private final ObjectMapper objectMapper;

    public EventLogService(EventLogRepository eventLogRepository, ObjectMapper objectMapper) {
        this.eventLogRepository = eventLogRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public boolean isAlreadyReceived(String eventId) {
        return StringUtils.hasText(eventId)
                && eventLogRepository.existsByEventIdAndDirection(eventId, "RECEIVED");
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public EventLog logEvent(String eventId,
                             String routingKey,
                             String direction,
                             String status,
                             Object payloadObj,
                             Instant occurredAt) {
        EventLog entry = EventLog.builder()
                .eventId(eventId)
                .routingKey(routingKey)
                .direction(direction)
                .status(status)
                .payload(serializePayload(payloadObj))
                .occurredAt(occurredAt)
                .processedAt(Instant.now())
                .build();
        return eventLogRepository.save(entry);
    }

    @Transactional(readOnly = true)
    public Page<EventLog> getEvents(String direction, String routingKey, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = size <= 0 ? 20 : Math.min(size, 100);
        Pageable pageable = PageRequest.of(safePage, safeSize,
                Sort.by(Sort.Direction.DESC, "processedAt", "occurredAt"));

        boolean hasDirection = StringUtils.hasText(direction);
        boolean hasRoutingKey = StringUtils.hasText(routingKey);

        if (hasDirection && hasRoutingKey) {
            return eventLogRepository.findByDirectionIgnoreCaseAndRoutingKeyIgnoreCase(
                    direction.trim(), routingKey.trim(), pageable);
        }
        if (hasDirection) {
            return eventLogRepository.findByDirectionIgnoreCase(direction.trim(), pageable);
        }
        if (hasRoutingKey) {
            return eventLogRepository.findByRoutingKeyIgnoreCase(routingKey.trim(), pageable);
        }
        return eventLogRepository.findAll(pageable);
    }

    private String serializePayload(Object payloadObj) {
        if (payloadObj == null) {
            return null;
        }
        if (payloadObj instanceof String str) {
            return str;
        }
        try {
            return objectMapper.writeValueAsString(payloadObj);
        } catch (JsonProcessingException ex) {
            return String.valueOf(payloadObj);
        }
    }
}
