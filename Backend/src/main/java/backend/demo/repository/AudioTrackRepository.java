package backend.demo.repository;

import backend.demo.entity.AudioTrack;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AudioTrackRepository extends JpaRepository<AudioTrack, Long> {
    List<AudioTrack> findByMediaIdOrderByDefaultTrackDescIdAsc(String mediaId);
    List<AudioTrack> findByMediaIdAndActiveTrueOrderByDefaultTrackDescIdAsc(String mediaId);
    Optional<AudioTrack> findByMediaIdAndLanguageCodeIgnoreCaseAndActiveTrue(String mediaId, String languageCode);
    boolean existsByMediaIdAndLanguageCodeIgnoreCaseAndActiveTrue(String mediaId, String languageCode);
    void deleteByMediaId(String mediaId);
}
