package backend.demo.repository;

import backend.demo.entity.MediaItem;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MediaItemRepository extends JpaRepository<MediaItem, String> {
    List<MediaItem> findByInCatalogTrueAndPublishedTrueOrderByCreatedAtDesc();
    List<MediaItem> findByFeaturedTrueAndPublishedTrueOrderByFeaturedOrderAsc();
    List<MediaItem> findByKidsFriendlyTrueAndPublishedTrueOrderByCreatedAtDesc();
    List<MediaItem> findAllByOrderByCreatedAtDesc();
    List<MediaItem> findByProcessingStatusIn(Collection<String> statuses);
}
