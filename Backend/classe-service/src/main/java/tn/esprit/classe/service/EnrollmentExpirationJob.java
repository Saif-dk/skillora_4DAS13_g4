package tn.esprit.classe.service;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.classe.model.Enrollment;
import tn.esprit.classe.model.EnrollmentStatus;
import tn.esprit.classe.repository.EnrollmentRepository;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class EnrollmentExpirationJob {

    private static final Logger log = LoggerFactory.getLogger(EnrollmentExpirationJob.class);

    private final EnrollmentRepository enrollmentRepository;
    private final OutboxPublisher outboxPublisher;

    @Value("${skillora.enrollment.pending-payment-ttl-minutes:30}")
    private long ttlMinutes;

    @Scheduled(fixedDelayString = "${skillora.enrollment.expiration-delay-ms:60000}")
    @Transactional
    public void expirePendingPayments() {
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(ttlMinutes);
        List<Enrollment> expired = enrollmentRepository.findByStatusAndEnrolledAtBefore(EnrollmentStatus.PENDING_PAYMENT, cutoff);
        for (Enrollment e : expired) {
            e.setStatus(EnrollmentStatus.CANCELLED);
            enrollmentRepository.save(e);
            Long classId = e.getClassroom() == null ? null : e.getClassroom().getId();
            outboxPublisher.publishEnrollmentCancelled(String.valueOf(e.getId()), classId, e.getStudentId(), "EXPIRED", null);
            log.info("Enrollment {} expired (PENDING_PAYMENT > {} min)", e.getId(), ttlMinutes);
        }
    }
}
