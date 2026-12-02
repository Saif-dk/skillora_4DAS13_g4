package com.elearning.complaint.repository;

import com.elearning.complaint.entity.ComplaintReply;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ComplaintReplyRepository extends JpaRepository<ComplaintReply, String> {
}
