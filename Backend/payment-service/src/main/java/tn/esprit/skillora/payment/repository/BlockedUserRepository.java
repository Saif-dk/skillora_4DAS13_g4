package tn.esprit.skillora.payment.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.skillora.payment.domain.BlockedUser;

public interface BlockedUserRepository extends JpaRepository<BlockedUser, String> {
}
