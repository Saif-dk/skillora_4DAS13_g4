package com.elearning.complaint.service;

import com.elearning.complaint.config.RabbitConfig;
import com.elearning.complaint.entity.BlockedUser;
import com.elearning.complaint.event.SkilloraEvent;
import com.elearning.complaint.event.UserLifecyclePayload;
import com.elearning.complaint.repository.BlockedUserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Component
public class UserEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(UserEventConsumer.class);

    private final BlockedUserRepository blockedUserRepository;
    private final EventLogService eventLogService;
    private final ObjectMapper objectMapper;

    public UserEventConsumer(BlockedUserRepository blockedUserRepository,
                             EventLogService eventLogService,
                             ObjectMapper objectMapper) {
        this.blockedUserRepository = blockedUserRepository;
        this.eventLogService = eventLogService;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = RabbitConfig.COMPLAINT_USER_QUEUE)
    @Transactional
    public void handleUserEvent(SkilloraEvent event) {
        if (event == null || event.eventId() == null) {
            log.warn("Received null or malformed user event");
            return;
        }

        if (eventLogService.isAlreadyReceived(event.eventId())) {
            log.debug("Duplicate user event ignored: {}", event.eventId());
            eventLogService.logEvent(
                    event.eventId(), event.eventType(), "RECEIVED", "DUPLICATE", event, event.occurredAt());
            return;
        }

        UserLifecyclePayload payload = objectMapper.convertValue(event.payload(), UserLifecyclePayload.class);
        if (payload == null || payload.userId() == null) {
            log.warn("User event missing userId: {}", event.eventId());
            return;
        }

        switch (event.eventType()) {
            case "user.deactivated", "user.deleted" -> {
                if (!blockedUserRepository.existsById(payload.userId())) {
                    blockedUserRepository.save(BlockedUser.builder()
                            .userId(payload.userId())
                            .reason(event.eventType())
                            .blockedAt(Instant.now())
                            .build());
                }
            }
            case "user.activated" -> {
                if (blockedUserRepository.existsById(payload.userId())) {
                    blockedUserRepository.deleteById(payload.userId());
                }
            }
            default -> log.warn("Unhandled user event type: {}", event.eventType());
        }

        eventLogService.logEvent(event.eventId(), event.eventType(), "RECEIVED", "OK", event, event.occurredAt());
    }
}
