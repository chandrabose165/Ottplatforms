package backend.demo.repository;

import backend.demo.entity.SportsEvent;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SportsEventRepository extends JpaRepository<SportsEvent, String> {
    List<SportsEvent> findAllByOrderBySortOrderAsc();
}
