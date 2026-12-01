package backend.demo.repository;

import backend.demo.entity.SubscriptionPlan;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubscriptionPlanRepository extends JpaRepository<SubscriptionPlan, String> {
    List<SubscriptionPlan> findAllByOrderBySortOrderAsc();
}
