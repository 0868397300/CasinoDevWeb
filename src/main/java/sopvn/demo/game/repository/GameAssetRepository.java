package sopvn.demo.game.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import sopvn.demo.game.entity.GameAssetEntity;

public interface GameAssetRepository extends JpaRepository<GameAssetEntity, Long>{
	@Query("SELECT g FROM GameAssetEntity g WHERE g.game.id = :gameId")
	Page<GameAssetEntity> findByGameIdPaging(@Param("gameId") long gameId, Pageable pageable);
}
