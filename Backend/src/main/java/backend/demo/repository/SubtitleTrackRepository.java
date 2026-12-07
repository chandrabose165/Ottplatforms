package backend.demo.repository;

import backend.demo.entity.SubtitleTrack;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubtitleTrackRepository extends JpaRepository<SubtitleTrack, Long> {
    List<SubtitleTrack> findByMediaIdOrderByDefaultTrackDescIdAsc(String mediaId);
    List<SubtitleTrack> findByMediaIdAndActiveTrueOrderByDefaultTrackDescIdAsc(String mediaId);
    Optional<SubtitleTrack> findByMediaIdAndLanguageCodeIgnoreCaseAndActiveTrue(String mediaId, String languageCode);
    void deleteByMediaId(String mediaId);
}
