package backend.demo.repository;

import backend.demo.entity.Episode;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EpisodeRepository extends JpaRepository<Episode, Long> {
    List<Episode> findBySeasonIdOrderByEpisodeNumberAsc(Long seasonId);
    List<Episode> findBySeriesIdOrderBySeasonIdAscEpisodeNumberAsc(String seriesId);
    Optional<Episode> findBySeasonIdAndEpisodeNumber(Long seasonId, Integer episodeNumber);
    List<Episode> findByProcessingStatusIn(Collection<String> statuses);
    void deleteBySeasonId(Long seasonId);
    void deleteBySeriesId(String seriesId);
}
