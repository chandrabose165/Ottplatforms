package backend.demo.repository;

import backend.demo.entity.SportsTeam;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SportsTeamRepository extends JpaRepository<SportsTeam, String> {
    List<SportsTeam> findAllByOrderByNameAsc();
    List<SportsTeam> findBySportIgnoreCaseOrderByNameAsc(String sport);
}
