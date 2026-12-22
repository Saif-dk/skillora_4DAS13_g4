package tn.esprit.classe.service;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.classe.dto.EventEnvelope;
import tn.esprit.classe.model.Classroom;
import tn.esprit.classe.model.Enrollment;
import tn.esprit.classe.model.EnrollmentStatus;
import tn.esprit.classe.model.ProcessedEvent;
import tn.esprit.classe.repository.ClassroomRepository;
import tn.esprit.classe.repository.EnrollmentRepository;
import tn.esprit.classe.repository.ProcessedEventRepository;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

@Service
@Transactional
@RequiredArgsConstructor
public class PaymentEventService {

    private static final Logger log = LoggerFactory.getLogger(PaymentEventService.class);
    private static final String CONSUMER = "skillora-classroom-service";

    private final EnrollmentRepository enrollmentRepository;
    private final ClassroomRepository classroomRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final OutboxPublisher outboxPublisher;

    public void handlePaymentSucceeded(EventEnvelope event) {
        if (isDuplicate(event)) return;
        markProcessed(event);

        Map<String, Object> data = data(event);
        String enrollmentId = str(data, "enrollmentId");
        String paymentId = str(data, "paymentId");
        String studentId = str(data, "studentId");
        String courseId = str(data, "courseId");
        if (enrollmentId == null) {
            log.warn("payment.succeeded {} missing enrollmentId, skipped", event.getEventId());
            return;
        }
        Optional<Enrollment> opt = enrollmentRepository.findById(Long.valueOf(enrollmentId));
        if (opt.isEmpty()) {
            log.warn("payment.succeeded {} enrollment {} not found", event.getEventId(), enrollmentId);
            outboxPublisher.publishEnrollmentActivationFailed(paymentId, enrollmentId, "ENROLLMENT_NOT_FOUND", event.getEventId());
            return;
        }
        Enrollment e = opt.get();
        String actualCourseId = e.getClassroom() == null ? null : e.getClassroom().getCourseId();
        if (e.getStatus() == EnrollmentStatus.PENDING_PAYMENT
                && (studentId == null || studentId.equals(e.getStudentId()))
                && (courseId == null || courseId.equals(actualCourseId))) {
            e.setStatus(EnrollmentStatus.ACTIVE);
            enrollmentRepository.save(e);
            outboxPublisher.publishEnrollmentActivated(String.valueOf(e.getId()),
                    e.getClassroom().getId(), actualCourseId, e.getStudentId(), event.getEventId());
            log.info("Enrollment {} activated by payment {}", e.getId(), paymentId);
            return;
        }
        String reason = "NOT_ACTIVATABLE:" + e.getStatus().name();
        log.info("Enrollment {} not activatable (status={}), emitting activation_failed", e.getId(), e.getStatus());
        outboxPublisher.publishEnrollmentActivationFailed(paymentId, String.valueOf(e.getId()), reason, event.getEventId());
    }

    public void handlePaymentFailed(EventEnvelope event) {
        if (isDuplicate(event)) return;
        markProcessed(event);
        Map<String, Object> data = data(event);
        String enrollmentId = str(data, "enrollmentId");
        if (enrollmentId == null) return;
        enrollmentRepository.findById(Long.valueOf(enrollmentId)).ifPresent(e -> {
            if (e.getStatus() == EnrollmentStatus.PENDING_PAYMENT) {
                e.setStatus(EnrollmentStatus.CANCELLED);
                enrollmentRepository.save(e);
                Long classId = e.getClassroom() == null ? null : e.getClassroom().getId();
                outboxPublisher.publishEnrollmentCancelled(String.valueOf(e.getId()), classId, e.getStudentId(),
                        "PAYMENT_FAILED", event.getEventId());
            }
        });
    }

    public void handlePaymentRefunded(EventEnvelope event) {
        if (isDuplicate(event)) return;
        markProcessed(event);
        Map<String, Object> data = data(event);
        String refundType = str(data, "refundType");
        String enrollmentId = str(data, "enrollmentId");
        if (enrollmentId == null) return;
        if (!"FULL".equalsIgnoreCase(refundType)) {
            log.info("payment.refunded {} partial/no-op for enrollment {}", event.getEventId(), enrollmentId);
            return;
        }
        enrollmentRepository.findById(Long.valueOf(enrollmentId)).ifPresent(e -> {
            if (e.getStatus() != EnrollmentStatus.CANCELLED) {
                e.setStatus(EnrollmentStatus.CANCELLED);
                enrollmentRepository.save(e);
                Long classId = e.getClassroom() == null ? null : e.getClassroom().getId();
                outboxPublisher.publishEnrollmentCancelled(String.valueOf(e.getId()), classId, e.getStudentId(),
                        "REFUNDED", event.getEventId());
            }
        });
    }

    public void handleCourseUnpublished(String eventId, String courseId) {
        if (eventId != null && processedEventRepository.existsByEventIdAndConsumer(eventId, CONSUMER)) return;
        if (eventId != null) {
            ProcessedEvent pe = new ProcessedEvent();
            pe.setEventId(eventId);
            pe.setConsumer(CONSUMER);
            pe.setProcessedAt(LocalDateTime.now());
            processedEventRepository.save(pe);
        }
        if (courseId == null || courseId.isBlank()) return;
        for (Classroom c : classroomRepository.findByCourseId(courseId)) {
            // block new enrollments for this course's classes; existing ACTIVE enrollments unchanged
            if (c.getStatus() != tn.esprit.classe.model.ClassroomStatus.INACTIVE) {
                c.setStatus(tn.esprit.classe.model.ClassroomStatus.INACTIVE);
                classroomRepository.save(c);
            }
        }
        log.info("course.unpublished handled for courseId={}", courseId);
    }

    private boolean isDuplicate(EventEnvelope event) {
        if (event == null || event.getEventId() == null || event.getEventId().isBlank()) {
            log.warn("Event missing eventId, ignored");
            return true;
        }
        if (processedEventRepository.existsByEventIdAndConsumer(event.getEventId(), CONSUMER)) {
            log.info("Event {} already processed, skipped", event.getEventId());
            return true;
        }
        return false;
    }

    private void markProcessed(EventEnvelope event) {
        ProcessedEvent pe = new ProcessedEvent();
        pe.setEventId(event.getEventId());
        pe.setConsumer(CONSUMER);
        pe.setProcessedAt(LocalDateTime.now());
        processedEventRepository.save(pe);
    }

    private Map<String, Object> data(EventEnvelope event) {
        return event.getData() == null ? Map.of() : event.getData();
    }

    private String str(Map<String, Object> data, String key) {
        Object v = data.get(key);
        return v == null ? null : String.valueOf(v);
    }
}
