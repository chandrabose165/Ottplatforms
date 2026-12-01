package backend.demo.repository;

import backend.demo.entity.SubtitleTrack;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubtitleTrackRepository extends JpaRepository<SubtitleTrack, Long> {
    List<SubtitleTrack> findByMediaIdOrderByDefaultTrackDescIdAsc(String mediaId);
    void deleteByMediaId(String mediaId);
}
