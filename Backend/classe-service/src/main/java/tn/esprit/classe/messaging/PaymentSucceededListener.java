package tn.esprit.classe.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.classe.config.RabbitMQConfig;
import tn.esprit.classe.dto.PaymentData;
import tn.esprit.classe.dto.PaymentSucceededEvent;
import tn.esprit.classe.event.ClasseDomainEvent;
import tn.esprit.classe.event.CourseLifecyclePayload;
import tn.esprit.classe.event.EnrollmentLifecyclePayload;
import tn.esprit.classe.event.PaymentSucceededPayload;
import tn.esprit.classe.event.SkilloraEvent;
import tn.esprit.classe.event.UserLifecyclePayload;
import tn.esprit.classe.model.BlockedUser;
import tn.esprit.classe.model.Classroom;
import tn.esprit.classe.model.ClassroomStatus;
import tn.esprit.classe.model.Enrollment;
import tn.esprit.classe.model.EnrollmentStatus;
import tn.esprit.classe.repository.BlockedUserRepository;
import tn.esprit.classe.repository.ClassroomRepository;
import tn.esprit.classe.repository.EnrollmentRepository;
import tn.esprit.classe.service.EventLogService;
import tn.esprit.classe.service.PaymentEventService;

import java.time.Instant;
import java.util.List;

@Component
@RequiredArgsConstructor
public class PaymentSucceededListener {

    private static final Logger log = LoggerFactory.getLogger(PaymentSucceededListener.class);

    private final PaymentEventService paymentEventService;
    private final BlockedUserRepository blockedUserRepository;
    private final ClassroomRepository classroomRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final EventLogService eventLogService;
    private final ApplicationEventPublisher applicationEventPublisher;
    private final ObjectMapper objectMapper;

    @RabbitListener(queues = RabbitMQConfig.QUEUE_NAME)
    @Transactional
    public void handleEvent(SkilloraEvent event) {
        if (event == null || event.eventId() == null) {
            log.warn("Received null or malformed event");
            return;
        }

        if (eventLogService.isAlreadyReceived(event.eventId())) {
            log.debug("Duplicate event ignored: {}", event.eventId());
            eventLogService.logEvent(
                    event.eventId(), event.eventType(), "RECEIVED", "DUPLICATE", event, event.occurredAt());
            return;
        }

        String type = event.eventType() != null ? event.eventType() : "";
        switch (type) {
            case "payment.succeeded" -> {
                PaymentSucceededPayload p = objectMapper.convertValue(event.payload(), PaymentSucceededPayload.class);
                PaymentData data = new PaymentData(
                        p.paymentId(), p.enrollmentId(), p.studentId(), p.amount(), p.currency());
                PaymentSucceededEvent legacyEvent = new PaymentSucceededEvent(
                        event.eventId(),
                        "PaymentSucceeded",
                        event.occurredAt() != null ? event.occurredAt().toString() : Instant.now().toString(),
                        data
                );
                paymentEventService.process(legacyEvent);
            }
            case "payment.failed", "payment.refunded" -> {
                PaymentSucceededPayload p = objectMapper.convertValue(event.payload(), PaymentSucceededPayload.class);
                Long enrollmentId = p != null ? p.enrollmentId() : null;
                paymentEventService.processFailureOrRefund(event.eventId(), enrollmentId, type);
            }
            case "course.archived", "course.deleted" -> {
                CourseLifecyclePayload p = objectMapper.convertValue(event.payload(), CourseLifecyclePayload.class);
                if (p != null && p.courseId() != null) {
                    List<Classroom> classrooms = classroomRepository.findByCourseId(p.courseId());
                    if (!classrooms.isEmpty()) {
                        classrooms.forEach(c -> c.setStatus(ClassroomStatus.INACTIVE));
                        classroomRepository.saveAll(classrooms);
                        log.info("{} classes passées INACTIVE suite à {} (courseId={})",
                                classrooms.size(), type, p.courseId());
                    }
                }
            }
            case "user.deactivated", "user.deleted" -> {
                UserLifecyclePayload p = objectMapper.convertValue(event.payload(), UserLifecyclePayload.class);
                if (p != null && p.userId() != null) {
                    if (!blockedUserRepository.existsById(p.userId())) {
                        blockedUserRepository.save(BlockedUser.builder()
                                .userId(p.userId())
                                .reason(type)
                                .blockedAt(Instant.now())
                                .build());
                    }
                    List<Enrollment> pending = enrollmentRepository.findByStudentIdAndStatus(
                            p.userId(), EnrollmentStatus.PENDING_PAYMENT);
                    if (!pending.isEmpty()) {
                        pending.forEach(e -> e.setStatus(EnrollmentStatus.CANCELLED));
                        List<Enrollment> saved = enrollmentRepository.saveAll(pending);
                        for (Enrollment cancelled : saved) {
                            Classroom classroom = cancelled.getClassroom();
                            applicationEventPublisher.publishEvent(new ClasseDomainEvent(
                                    "class.enrollment.cancelled",
                                    new EnrollmentLifecyclePayload(
                                            cancelled.getId(),
                                            classroom != null ? classroom.getId() : null,
                                            classroom != null ? classroom.getCourseId() : null,
                                            cancelled.getStudentId()
                                    )
                            ));
                        }
                        log.info("{} inscriptions PENDING_PAYMENT annulées pour userId={} ({})",
                                saved.size(), p.userId(), type);
                    }
                }
            }
            case "user.activated" -> {
                UserLifecyclePayload p = objectMapper.convertValue(event.payload(), UserLifecyclePayload.class);
                if (p != null && p.userId() != null && blockedUserRepository.existsById(p.userId())) {
                    blockedUserRepository.deleteById(p.userId());
                }
            }
            default -> log.debug("Event received on classe-service.events: {}", type);
        }

        eventLogService.logEvent(event.eventId(), type, "RECEIVED", "OK", event, event.occurredAt());
    }
}
