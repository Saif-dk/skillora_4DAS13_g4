package com.elearning.complaint.repository;

import com.elearning.complaint.entity.ComplaintReply;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface ComplaintReplyRepository extends JpaRepository<ComplaintReply, String> {

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update ComplaintReply r set r.senderId = :anonymousId, r.senderRole = :anonymousRole "
            + "where r.senderId = :userId")
    int anonymizeSender(
            @Param("userId") String userId,
            @Param("anonymousId") String anonymousId,
            @Param("anonymousRole") String anonymousRole);
}
