package backend.demo.repository;

import backend.demo.entity.UserFavorite;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserFavoriteRepository extends JpaRepository<UserFavorite, Long> {
    List<UserFavorite> findByUserIdOrderByCreatedAtAsc(Long userId);
    Optional<UserFavorite> findByUserIdAndMediaId(Long userId, String mediaId);
    boolean existsByUserIdAndMediaId(Long userId, String mediaId);
    void deleteByUserIdAndMediaId(Long userId, String mediaId);
    void deleteByMediaId(String mediaId);
}
