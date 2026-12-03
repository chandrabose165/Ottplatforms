package backend.demo.repository;

import backend.demo.entity.RefundRecord;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RefundRecordRepository extends JpaRepository<RefundRecord, String> {
    List<RefundRecord> findByPaymentTransactionIdOrderByCreatedAtDesc(String paymentTransactionId);
    Optional<RefundRecord> findByRazorpayRefundId(String razorpayRefundId);
    Optional<RefundRecord> findByIdempotencyKey(String idempotencyKey);
    List<RefundRecord> findByStatusInOrderByCreatedAtAsc(Collection<String> statuses);
    List<RefundRecord> findAllByOrderByCreatedAtDesc();
}
