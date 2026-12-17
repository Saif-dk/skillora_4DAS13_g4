package tn.esprit.examen.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import tn.esprit.examen.model.BlockedUser;

public interface BlockedUserRepository extends MongoRepository<BlockedUser, String> {
}
