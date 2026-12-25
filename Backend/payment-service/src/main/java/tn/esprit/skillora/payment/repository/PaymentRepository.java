
package tn.esprit.skillora.payment.repository;

import tn.esprit.skillora.payment.domain.Payment;
import tn.esprit.skillora.payment.domain.PaymentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository
        extends JpaRepository<Payment, Long>,
        JpaSpecificationExecutor<Payment> {

    Page<Payment> findByStudentId(String studentId, Pageable pageable);

    List<Payment> findByStudentId(String studentId);

    boolean existsByStudentIdAndCourseIdAndStatusIn(
            String studentId,
            String courseId,
            Collection<PaymentStatus> statuses
    );

    Optional<Payment> findByStudentIdAndIdempotencyKey(
            String studentId,
            String idempotencyKey
    );

    /**
     * Prevents two administrators from deciding the same payment
     * simultaneously.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.id = :id")
    Optional<Payment> findByIdForUpdate(@Param("id") Long id);
}
