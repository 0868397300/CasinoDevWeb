package sopvn.demo.game.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Pageable;

import sopvn.demo.game.entity.GameProviderEntity;
import sopvn.demo.game.entity.JackpotPoolEntity;

public interface JackpotPoolRepository extends JpaRepository<JackpotPoolEntity, Long>{
	@Query("SELECT g FROM JackpotPoolEntity g WHERE g.game.id = :gameId ORDER BY g.id DESC")
	List<JackpotPoolEntity> findAllByGameId(@Param("gameId") long gameId);
}
