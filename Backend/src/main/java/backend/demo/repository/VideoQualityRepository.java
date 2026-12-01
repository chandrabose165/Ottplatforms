package backend.demo.repository;

import backend.demo.entity.VideoQuality;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VideoQualityRepository extends JpaRepository<VideoQuality, Long> {
    List<VideoQuality> findByMediaIdOrderByHeightAsc(String mediaId);
    void deleteByMediaId(String mediaId);
}
