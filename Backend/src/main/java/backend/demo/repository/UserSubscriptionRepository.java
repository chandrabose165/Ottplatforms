package backend.demo.repository;

import backend.demo.entity.UserSubscription;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserSubscriptionRepository extends JpaRepository<UserSubscription, Long> {
    Optional<UserSubscription> findByUserId(Long userId);
    Optional<UserSubscription> findByRazorpaySubscriptionId(String razorpaySubscriptionId);
    Optional<UserSubscription> findByLatestTransactionId(String latestTransactionId);
    List<UserSubscription> findByStatusIn(Collection<String> statuses);
}
