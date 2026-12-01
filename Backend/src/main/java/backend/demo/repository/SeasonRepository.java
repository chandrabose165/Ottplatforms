package backend.demo.repository;

import backend.demo.entity.Season;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SeasonRepository extends JpaRepository<Season, Long> {
    List<Season> findBySeriesIdOrderBySeasonNumberAsc(String seriesId);
    Optional<Season> findBySeriesIdAndSeasonNumber(String seriesId, Integer seasonNumber);
    void deleteBySeriesId(String seriesId);
}
