package tn.esprit.skillora.payment.repository;

import tn.esprit.skillora.payment.domain.Refund;
import tn.esprit.skillora.payment.domain.RefundStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.List;

public interface RefundRepository extends JpaRepository<Refund, Long> {

    Page<Refund> findByPayment_Id(Long paymentId, Pageable pageable);

    Page<Refund> findByStatus(RefundStatus status, Pageable pageable);

    List<Refund> findByRequestedBy(String requestedBy);

    List<Refund> findByDecidedBy(String decidedBy);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Refund r where r.id = :id")
    Optional<Refund> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            select coalesce(sum(r.amount), 0)
            from Refund r
            where r.payment.id = :paymentId and r.status = :status
            """)
    BigDecimal sumAmountByPaymentAndStatus(
            @Param("paymentId") Long paymentId,
            @Param("status") RefundStatus status);
}
