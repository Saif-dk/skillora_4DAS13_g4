package tn.esprit.examen.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.examen.config.RabbitConfig;
import tn.esprit.examen.event.CourseLifecyclePayload;
import tn.esprit.examen.event.SkilloraEvent;
import tn.esprit.examen.event.UserLifecyclePayload;
import tn.esprit.examen.model.BlockedUser;
import tn.esprit.examen.model.Examen;
import tn.esprit.examen.model.StatutExamen;
import tn.esprit.examen.repository.BlockedUserRepository;
import tn.esprit.examen.repository.ExamenRepository;

import java.time.Instant;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class ExamenEventConsumer {

    private final BlockedUserRepository blockedUserRepository;
    private final ExamenRepository examenRepository;
    private final EventLogService eventLogService;
    private final ObjectMapper objectMapper;

    @RabbitListener(queues = RabbitConfig.QUEUE_NAME)
    public void handleEvent(SkilloraEvent event) {
        if (event == null || event.eventId() == null || event.eventType() == null) {
            log.warn("Événement Skillora invalide ignoré dans examen-service");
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
        if ("course.archived".equals(type) || "course.deleted".equals(type)) {
            CourseLifecyclePayload payload = objectMapper.convertValue(event.payload(), CourseLifecyclePayload.class);
            if (payload != null && payload.courseId() != null) {
                List<Examen> examens = examenRepository.findByCourseId(String.valueOf(payload.courseId()));
                if (!examens.isEmpty()) {
                    examens.forEach(e -> e.setStatut(StatutExamen.DESACTIVE));
                    examenRepository.saveAll(examens);
                    log.info("{} examens désactivés suite à {} (courseId={})",
                            examens.size(), type, payload.courseId());
                }
            }
        } else if ("class.enrollment.cancelled".equals(type)) {
            log.info("Événement class.enrollment.cancelled reçu (eventId={}) — contrôle temps réel assuré par appel Feign synchrone",
                    event.eventId());
        } else if ("user.deactivated".equals(type) || "user.deleted".equals(type)) {
            UserLifecyclePayload payload = objectMapper.convertValue(event.payload(), UserLifecyclePayload.class);
            if (payload != null && payload.userId() != null && !payload.userId().isBlank()) {
                if (!blockedUserRepository.existsById(payload.userId())) {
                    blockedUserRepository.save(new BlockedUser(payload.userId(), type, Instant.now()));
                }
                log.info("Utilisateur bloqué dans examen-service userId={} reason={}", payload.userId(), type);
            }
        } else if ("user.activated".equals(type)) {
            UserLifecyclePayload payload = objectMapper.convertValue(event.payload(), UserLifecyclePayload.class);
            if (payload != null && payload.userId() != null && !payload.userId().isBlank()) {
                blockedUserRepository.deleteById(payload.userId());
                log.info("Utilisateur débloqué dans examen-service userId={}", payload.userId());
            }
        } else {
            log.info("Événement reçu dans examen-service eventType={} eventId={}", type, event.eventId());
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
