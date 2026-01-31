package sopvn.demo.game.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import sopvn.demo.game.entity.RngGameState;

import java.util.Optional;

public interface RngGameStateRepository extends JpaRepository<RngGameState, Long> {
    Optional<RngGameState> findByUserIdAndGameCode(Long userId, String gameCode);
    void deleteByUserIdAndGameCode(Long userId, String gameCode);
}