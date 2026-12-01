package backend.demo.repository;

import backend.demo.entity.SportsTournament;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SportsTournamentRepository extends JpaRepository<SportsTournament, String> {
    List<SportsTournament> findAllByOrderByNameAsc();
    List<SportsTournament> findBySportIgnoreCaseOrderByNameAsc(String sport);
}
