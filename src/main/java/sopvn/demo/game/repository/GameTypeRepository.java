package sopvn.demo.game.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import sopvn.demo.game.entity.GameTypeEntity;

public interface GameTypeRepository extends JpaRepository<GameTypeEntity, Long>{
	@Query("SELECT g FROM GameTypeEntity g ORDER BY g DESC")
	Page<GameTypeEntity> findAllPaging(Pageable pageable);
}
