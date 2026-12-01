package backend.demo.repository;

import backend.demo.entity.MediaRating;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MediaRatingRepository extends JpaRepository<MediaRating, Long> {
    Optional<MediaRating> findByUserIdAndMediaId(Long userId, String mediaId);
    List<MediaRating> findByUserId(Long userId);
    void deleteByMediaId(String mediaId);
}
