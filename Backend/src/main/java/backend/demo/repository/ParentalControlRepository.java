package backend.demo.repository;

import backend.demo.entity.ParentalControlSettings;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ParentalControlRepository extends JpaRepository<ParentalControlSettings, Long> {
    Optional<ParentalControlSettings> findByUserId(Long userId);
}
