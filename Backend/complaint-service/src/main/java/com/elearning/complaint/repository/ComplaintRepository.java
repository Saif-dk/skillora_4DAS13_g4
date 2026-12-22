package com.elearning.complaint.repository;

import com.elearning.complaint.entity.Complaint;
import com.elearning.complaint.entity.ComplaintStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ComplaintRepository extends JpaRepository<Complaint, String> {

    List<Complaint> findByRequesterId(String requesterId);

    List<Complaint> findByStatus(ComplaintStatus status);

    List<Complaint> findByRequesterIdAndStatus(String requesterId, ComplaintStatus status);

    boolean existsByCategoryId(String categoryId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Complaint c set c.requesterId = :anonymousId where c.requesterId = :userId")
    int anonymizeRequester(
            @Param("userId") String userId,
            @Param("anonymousId") String anonymousId);
}
