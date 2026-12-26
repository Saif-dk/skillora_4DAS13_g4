package com.elearning.user.repository;


import com.elearning.user.model.User;
import org.springframework.data.mongodb.repository.MongoRepository;
import java.util.List;

import java.util.Optional;

public interface UserRepository extends MongoRepository<User, String> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    List<User> findByStatus(com.elearning.user.model.UserStatus status);

    Optional<User> findByKeycloakId(String keycloakId);

}
