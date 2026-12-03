package backend.demo.repository;

import backend.demo.entity.PaymentTransaction;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, String> {
    List<PaymentTransaction> findAllByOrderByCreatedAtDesc();
    List<PaymentTransaction> findByStatusOrderByCreatedAtDesc(String status);
    List<PaymentTransaction> findByStatusInOrderByCreatedAtDesc(Collection<String> statuses);
    List<PaymentTransaction> findByStatusInOrderByCreatedAtAsc(Collection<String> statuses);
    List<PaymentTransaction> findByUserIdOrderByCreatedAtDesc(Long userId);
    Optional<PaymentTransaction> findByUserIdAndIdempotencyKey(Long userId, String idempotencyKey);
    Optional<PaymentTransaction> findByRazorpayOrderId(String razorpayOrderId);
    Optional<PaymentTransaction> findByRazorpayPaymentId(String razorpayPaymentId);
    Optional<PaymentTransaction> findTopByRazorpaySubscriptionIdOrderByCreatedAtDesc(String razorpaySubscriptionId);
    Optional<PaymentTransaction> findByRazorpayInvoiceId(String razorpayInvoiceId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from PaymentTransaction t where t.id = :id")
    Optional<PaymentTransaction> findByIdForUpdate(@Param("id") String id);
}
