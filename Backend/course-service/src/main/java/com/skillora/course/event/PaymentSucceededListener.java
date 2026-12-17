package com.skillora.course.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillora.course.config.RabbitMQConfig;
import com.skillora.course.domain.entity.BlockedUser;
import com.skillora.course.domain.entity.ProcessedEvent;
import com.skillora.course.repository.BlockedUserRepository;
import com.skillora.course.repository.CourseRepository;
import com.skillora.course.repository.ProcessedEventRepository;
import com.skillora.course.service.EventLogService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;

@Component
public class PaymentSucceededListener {

    private static final Logger log = LoggerFactory.getLogger(PaymentSucceededListener.class);

    private final ProcessedEventRepository processedEventRepository;
    private final BlockedUserRepository blockedUserRepository;
    private final CourseRepository courseRepository;
    private final EventLogService eventLogService;
    private final ObjectMapper objectMapper;

    public PaymentSucceededListener(ProcessedEventRepository processedEventRepository,
                                    BlockedUserRepository blockedUserRepository,
                                    CourseRepository courseRepository,
                                    EventLogService eventLogService,
                                    ObjectMapper objectMapper) {
        this.processedEventRepository = processedEventRepository;
        this.blockedUserRepository = blockedUserRepository;
        this.courseRepository = courseRepository;
        this.eventLogService = eventLogService;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = RabbitMQConfig.QUEUE_NAME)
    @Transactional
    public void handleEvent(SkilloraEvent event) {
        if (event == null || event.eventId() == null || event.eventType() == null) {
            log.warn("Événement Skillora invalide ou sans eventId ignoré dans course-service");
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
        if ("payment.succeeded".equals(type)) {
            PaymentSucceededEvent paymentPayload = objectMapper.convertValue(event.payload(), PaymentSucceededEvent.class);
            if (!processedEventRepository.existsByEventId(event.eventId())) {
                ProcessedEvent processedEvent = new ProcessedEvent();
                processedEvent.setEventId(event.eventId());
                processedEvent.setEventType("PaymentSucceeded");
                processedEvent.setProcessedAt(LocalDateTime.now());
                processedEventRepository.save(processedEvent);
            }
            if (paymentPayload != null && paymentPayload.courseId() != null) {
                courseRepository.incrementEnrolledCount(paymentPayload.courseId());
            }
            log.info("Processed payment.succeeded eventId={} paymentId={} enrollmentId={} courseId={}",
                    event.eventId(),
                    paymentPayload != null ? paymentPayload.paymentId() : null,
                    paymentPayload != null ? paymentPayload.enrollmentId() : null,
                    paymentPayload != null ? paymentPayload.courseId() : null);
        } else if ("class.enrollment.activated".equals(type)) {
            ClassEnrollmentPayload enrollmentPayload = objectMapper.convertValue(event.payload(), ClassEnrollmentPayload.class);
            if (enrollmentPayload != null && enrollmentPayload.courseId() != null) {
                courseRepository.incrementEnrolledCount(enrollmentPayload.courseId());
                log.info("Processed class.enrollment.activated eventId={} enrollmentId={} courseId={}",
                        event.eventId(), enrollmentPayload.enrollmentId(), enrollmentPayload.courseId());
            }
        } else if ("user.deactivated".equals(type) || "user.deleted".equals(type)) {
            UserLifecyclePayload payload = objectMapper.convertValue(event.payload(), UserLifecyclePayload.class);
            if (payload != null && payload.userId() != null && !payload.userId().isBlank()) {
                if (!blockedUserRepository.existsById(payload.userId())) {
                    blockedUserRepository.save(new BlockedUser(payload.userId(), type, Instant.now()));
                }
                log.info("Utilisateur ajouté dans blocked_users userId={} reason={}", payload.userId(), type);
            }
        } else if ("user.activated".equals(type)) {
            UserLifecyclePayload payload = objectMapper.convertValue(event.payload(), UserLifecyclePayload.class);
            if (payload != null && payload.userId() != null && !payload.userId().isBlank()) {
                blockedUserRepository.deleteById(payload.userId());
                log.info("Utilisateur retiré de blocked_users userId={}", payload.userId());
            }
        } else {
            log.debug("Événement ignoré eventType={} eventId={}", type, event.eventId());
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
