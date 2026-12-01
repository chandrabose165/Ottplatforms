package backend.demo.repository;

import backend.demo.entity.AudioTrack;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AudioTrackRepository extends JpaRepository<AudioTrack, Long> {
    List<AudioTrack> findByMediaIdOrderByDefaultTrackDescIdAsc(String mediaId);
    void deleteByMediaId(String mediaId);
}
