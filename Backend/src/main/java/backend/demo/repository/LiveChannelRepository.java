package backend.demo.repository;

import backend.demo.entity.LiveChannel;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LiveChannelRepository extends JpaRepository<LiveChannel, Long> {
    List<LiveChannel> findAllByOrderByIdAsc();
}
