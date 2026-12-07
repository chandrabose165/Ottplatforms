package backend.demo.repository;

import backend.demo.entity.UserPlaybackPreference;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserPlaybackPreferenceRepository extends JpaRepository<UserPlaybackPreference, Long> {
    Optional<UserPlaybackPreference> findByUserId(Long userId);
    void deleteByUserId(Long userId);
}
