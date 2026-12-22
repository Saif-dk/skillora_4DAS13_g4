package tn.esprit.classe.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.classe.model.Enrollment;
import tn.esprit.classe.model.EnrollmentStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {

    List<Enrollment> findByClassroomId(Long classroomId);

    List<Enrollment> findByStudentId(String studentId);

    Optional<Enrollment> findByClassroomIdAndStudentId(Long classroomId, String studentId);

    long countByClassroomIdAndStatusNot(Long classroomId, EnrollmentStatus status);

    Page<Enrollment> findByClassroomIdAndStatus(Long classroomId, EnrollmentStatus status, Pageable pageable);

    List<Enrollment> findByStatusAndEnrolledAtBefore(EnrollmentStatus status, LocalDateTime before);

    Optional<Enrollment> findByIdAndStudentId(Long id, String studentId);
}
