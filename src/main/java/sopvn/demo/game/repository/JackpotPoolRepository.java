package sopvn.demo.game.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Pageable;

import sopvn.demo.game.entity.GameProviderEntity;
import sopvn.demo.game.entity.JackpotPoolEntity;

public interface JackpotPoolRepository extends JpaRepository<JackpotPoolEntity, Long>{
	@Query("SELECT g FROM JackpotPoolEntity g WHERE g.game.id = :gameId ORDER BY g.id DESC ")
	Page<JackpotPoolEntity> findAllPaging(@Param("gameId") long gameId,Pageable pageable);
}
