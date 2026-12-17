package tn.esprit.classe.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.classe.model.BlockedUser;

public interface BlockedUserRepository extends JpaRepository<BlockedUser, String> {
}
