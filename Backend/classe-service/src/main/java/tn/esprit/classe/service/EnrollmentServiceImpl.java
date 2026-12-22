package tn.esprit.classe.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.classe.dto.EligibilityResponse;
import tn.esprit.classe.dto.EnrollmentMapper;
import tn.esprit.classe.dto.EnrollmentRequest;
import tn.esprit.classe.dto.EnrollmentResponse;
import tn.esprit.classe.dto.PaymentCheckResponse;
import tn.esprit.classe.exception.BusinessException;
import tn.esprit.classe.exception.ConflictException;
import tn.esprit.classe.exception.ResourceNotFoundException;
import tn.esprit.classe.model.Classroom;
import tn.esprit.classe.model.ClassroomStatus;
import tn.esprit.classe.model.Enrollment;
import tn.esprit.classe.model.EnrollmentStatus;
import tn.esprit.classe.repository.ClassroomRepository;
import tn.esprit.classe.repository.EnrollmentRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
@RequiredArgsConstructor
public class EnrollmentServiceImpl implements EnrollmentService {

    private final EnrollmentRepository enrollmentRepository;
    private final ClassroomRepository classroomRepository;
    private final OutboxPublisher outboxPublisher;

    @Override
    public EnrollmentResponse enroll(Long classroomId, EnrollmentRequest request) {
        Classroom classroom = classroomRepository.findById(classroomId)
                .orElseThrow(() -> new ResourceNotFoundException("Classe introuvable"));
        if (classroom.getStatus() != ClassroomStatus.ACTIVE) {
            throw new BusinessException("La classe n'est pas active");
        }

        Optional<Enrollment> existing = enrollmentRepository
                .findByClassroomIdAndStudentId(classroomId, request.getStudentId());
        if (existing.isPresent() && existing.get().getStatus() != EnrollmentStatus.CANCELLED) {
            throw new ConflictException("L'Ǹtudiant est dǸj�� inscrit dans cette classe");
        }

        long activeEnrollments = enrollmentRepository
                .countByClassroomIdAndStatusNot(classroomId, EnrollmentStatus.CANCELLED);
        if (activeEnrollments >= classroom.getCapacity()) {
            throw new ConflictException("La capacitǸ de la classe est atteinte");
        }

        Enrollment enrollment;
        if (existing.isPresent()) {
            enrollment = existing.get();
            enrollment.setStatus(EnrollmentStatus.PENDING_PAYMENT);
            enrollment.setEnrolledAt(LocalDateTime.now());
        } else {
            enrollment = new Enrollment();
            enrollment.setClassroom(classroom);
            enrollment.setStudentId(request.getStudentId());
            enrollment.setEnrolledAt(LocalDateTime.now());
            enrollment.setStatus(EnrollmentStatus.PENDING_PAYMENT);
        }
        return EnrollmentMapper.toResponse(enrollmentRepository.save(enrollment));
    }

    @Override
    @Transactional(readOnly = true)
    public List<EnrollmentResponse> findByClassroom(Long classroomId) {
        if (!classroomRepository.existsById(classroomId)) {
            throw new ResourceNotFoundException("Classe introuvable");
        }
        return enrollmentRepository.findByClassroomId(classroomId).stream()
                .map(EnrollmentMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<EnrollmentResponse> findByStudent(String studentId) {
        return enrollmentRepository.findByStudentId(studentId).stream()
                .map(EnrollmentMapper::toResponse)
                .toList();
    }

    @Override
    public void cancel(Long enrollmentId) {
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Inscription introuvable"));
        if (enrollment.getStatus() == EnrollmentStatus.CANCELLED) {
            return;
        }
        enrollment.setStatus(EnrollmentStatus.CANCELLED);
        enrollmentRepository.save(enrollment);
        Long classId = enrollment.getClassroom() == null ? null : enrollment.getClassroom().getId();
        outboxPublisher.publishEnrollmentCancelled(String.valueOf(enrollment.getId()), classId,
                enrollment.getStudentId(), "ADMIN", null);
    }

    @Override
    @Transactional(readOnly = true)
    public EligibilityResponse eligibility(Long classroomId, String studentId) {
        if (!classroomRepository.existsById(classroomId)) {
            throw new ResourceNotFoundException("Classe introuvable");
        }
        Optional<Enrollment> enrollment = enrollmentRepository
                .findByClassroomIdAndStudentId(classroomId, studentId);
        boolean eligible = enrollment.isPresent()
                && enrollment.get().getStatus() == EnrollmentStatus.ACTIVE;
        String status = enrollment.map(value -> value.getStatus().name()).orElse(null);
        return new EligibilityResponse(eligible, status);
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentCheckResponse paymentCheck(Long enrollmentId, String studentId, String courseId) {
        Optional<Enrollment> found = enrollmentRepository.findById(enrollmentId);
        if (found.isEmpty()) {
            return new PaymentCheckResponse(false, false, null, null, null, false);
        }
        Enrollment e = found.get();
        boolean owned = e.getStudentId() != null && e.getStudentId().equals(studentId);
        String eCourseId = e.getClassroom() == null ? null : e.getClassroom().getCourseId();
        Long classId = e.getClassroom() == null ? null : e.getClassroom().getId();
        boolean courseMatch = courseId == null || courseId.isBlank() || courseId.equals(eCourseId);
        boolean payable = owned
                && e.getStatus() == EnrollmentStatus.PENDING_PAYMENT
                && courseMatch
                && classId != null;
        return new PaymentCheckResponse(true, owned, e.getStatus().name(), eCourseId, classId, payable);
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> roster(Long classId, String status, int page, int size) {
        if (!classroomRepository.existsById(classId)) {
            throw new ResourceNotFoundException("Classe introuvable");
        }
        EnrollmentStatus st = EnrollmentStatus.valueOf(status == null ? "ACTIVE" : status.toUpperCase());
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 200);
        return enrollmentRepository.findByClassroomIdAndStatus(classId, st, PageRequest.of(safePage, safeSize))
                .getContent().stream().map(Enrollment::getStudentId).distinct().toList();
    }
}
