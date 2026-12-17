package tn.esprit.skillora.payment.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.skillora.payment.config.RabbitConfig;
import tn.esprit.skillora.payment.domain.BlockedUser;
import tn.esprit.skillora.payment.event.SkilloraEvent;
import tn.esprit.skillora.payment.event.UserLifecyclePayload;
import tn.esprit.skillora.payment.repository.BlockedUserRepository;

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

    @RabbitListener(queues = RabbitConfig.QUEUE_NAME)
    @Transactional
    public void handleEvent(SkilloraEvent event) {
        if (event == null || event.eventId() == null || event.eventType() == null) {
            log.warn("Événement Skillora invalide ignoré dans payment-service");
            return;
        }

        if (eventLogService.isAlreadyReceived(event.eventId())) {
            log.info("Événement dupliqué ignoré eventId={} type={}", event.eventId(), event.eventType());
            eventLogService.record(
                    event.eventId(),
                    event.eventType(),
                    EventLogService.DIRECTION_RECEIVED,
                    EventLogService.STATUS_DUPLICATE,
                    event,
                    event.occurredAt()
            );
            return;
        }

        String type = event.eventType();
        if ("user.deactivated".equals(type) || "user.deleted".equals(type)) {
            UserLifecyclePayload payload = objectMapper.convertValue(event.payload(), UserLifecyclePayload.class);
            if (payload != null && payload.userId() != null && !payload.userId().isBlank()) {
                if (!blockedUserRepository.existsById(payload.userId())) {
                    blockedUserRepository.save(new BlockedUser(payload.userId(), type, Instant.now()));
                }
                log.info("Utilisateur bloqué dans payment-service userId={} reason={}", payload.userId(), type);
            }
        } else if ("user.activated".equals(type)) {
            UserLifecyclePayload payload = objectMapper.convertValue(event.payload(), UserLifecyclePayload.class);
            if (payload != null && payload.userId() != null && !payload.userId().isBlank()) {
                blockedUserRepository.deleteById(payload.userId());
                log.info("Utilisateur débloqué dans payment-service userId={}", payload.userId());
            }
        } else {
            log.debug("Événement ignoré dans payment-service eventType={}", type);
        }

        eventLogService.record(
                event.eventId(),
                type,
                EventLogService.DIRECTION_RECEIVED,
                EventLogService.STATUS_OK,
                event,
                event.occurredAt()
        );
    }
}
