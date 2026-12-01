package backend.demo.repository;

import backend.demo.entity.GameHistory;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GameHistoryRepository extends JpaRepository<GameHistory, Long> {
    List<GameHistory> findByUserIdAndProfileIdOrderByLastPlayedAtDesc(Long userId, String profileId);
    Optional<GameHistory> findByUserIdAndProfileIdAndGameId(Long userId, String profileId, String gameId);
}
