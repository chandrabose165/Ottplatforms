package backend.demo.repository;

import backend.demo.entity.UserDownload;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserDownloadRepository extends JpaRepository<UserDownload, Long> {
    List<UserDownload> findByUserIdOrderByCreatedAtDesc(Long userId);
    Optional<UserDownload> findByUserIdAndMediaId(Long userId, String mediaId);
    boolean existsByUserIdAndMediaId(Long userId, String mediaId);
    void deleteByUserIdAndMediaId(Long userId, String mediaId);
    void deleteByMediaId(String mediaId);
}
