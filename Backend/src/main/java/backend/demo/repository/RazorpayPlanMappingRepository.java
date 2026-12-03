package backend.demo.repository;

import backend.demo.entity.RazorpayPlanMapping;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RazorpayPlanMappingRepository extends JpaRepository<RazorpayPlanMapping, Long> {
    Optional<RazorpayPlanMapping> findByPlanIdAndBillingCycleAndRazorpayModeAndAmountPaise(
            String planId, String billingCycle, String razorpayMode, long amountPaise);
}
