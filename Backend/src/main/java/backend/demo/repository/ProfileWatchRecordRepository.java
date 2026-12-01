package backend.demo.repository;

import backend.demo.entity.ProfileWatchRecord;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProfileWatchRecordRepository extends JpaRepository<ProfileWatchRecord, Long> {
    List<ProfileWatchRecord> findByUserId(Long userId);
    List<ProfileWatchRecord> findByUserIdAndProfileIdOrderByWatchCountDesc(Long userId, String profileId);
    Optional<ProfileWatchRecord> findByUserIdAndProfileIdAndMediaId(Long userId, String profileId, String mediaId);
    void deleteByMediaId(String mediaId);
}
