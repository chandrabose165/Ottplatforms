package backend.demo.repository;

import backend.demo.entity.LiveProgram;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LiveProgramRepository extends JpaRepository<LiveProgram, Long> {
    List<LiveProgram> findByChannelIdOrderByIdAsc(Long channelId);
    List<LiveProgram> findAllByOrderByChannelIdAscIdAsc();
    void deleteByChannelId(Long channelId);
}
