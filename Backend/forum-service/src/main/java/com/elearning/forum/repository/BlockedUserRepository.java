package com.elearning.forum.repository;

import com.elearning.forum.model.BlockedUser;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface BlockedUserRepository extends MongoRepository<BlockedUser, String> {
}
