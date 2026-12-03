package backend.demo.repository;

import backend.demo.entity.RazorpayWebhookEvent;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RazorpayWebhookEventRepository extends JpaRepository<RazorpayWebhookEvent, Long> {
    Optional<RazorpayWebhookEvent> findByEventId(String eventId);
    boolean existsByEventId(String eventId);
    List<RazorpayWebhookEvent> findTop100ByOrderByReceivedAtDesc();
}
