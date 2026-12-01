package backend.demo.repository;

import backend.demo.entity.PasswordResetToken;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {
    Optional<PasswordResetToken> findTopByEmailIgnoreCaseAndUsedFalseOrderByIdDesc(String email);
}
