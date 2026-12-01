package backend.demo.repository;

import backend.demo.entity.UserProfile;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserProfileRepository extends JpaRepository<UserProfile, Long> {
    List<UserProfile> findByUserIdOrderByDefaultProfileDescDbIdAsc(Long userId);
    Optional<UserProfile> findByUserIdAndProfileId(Long userId, String profileId);
    void deleteByUserIdAndProfileId(Long userId, String profileId);
}
