package com.elearning.complaint.repository;

import com.elearning.complaint.entity.BlockedUser;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BlockedUserRepository extends JpaRepository<BlockedUser, String> {
}
