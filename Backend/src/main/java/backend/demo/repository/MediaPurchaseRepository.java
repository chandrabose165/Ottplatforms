package backend.demo.repository;

import backend.demo.entity.MediaPurchase;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MediaPurchaseRepository extends JpaRepository<MediaPurchase, Long> {
    List<MediaPurchase> findByUserIdAndMediaIdOrderByPurchasedAtDesc(Long userId, String mediaId);
    List<MediaPurchase> findByUserIdOrderByPurchasedAtDesc(Long userId);
    Optional<MediaPurchase> findByPaymentTransactionId(String paymentTransactionId);
}
