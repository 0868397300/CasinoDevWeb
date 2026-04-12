package sopvn.demo.game.crash.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import sopvn.demo.game.crash.entity.CrashCashout;

@Repository
public interface CrashCashoutRepository extends JpaRepository<CrashCashout, Long> {
}