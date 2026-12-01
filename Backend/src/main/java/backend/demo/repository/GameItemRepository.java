package backend.demo.repository;

import backend.demo.entity.GameItem;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GameItemRepository extends JpaRepository<GameItem, String> {
    List<GameItem> findAllByOrderBySortOrderAsc();
}
