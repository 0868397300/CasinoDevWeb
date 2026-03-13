package sopvn.demo.game.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import sopvn.demo.game.entity.GameEntity;

public interface GameAdminRepository extends JpaRepository<GameEntity, Long>{
	@Query("SELECT g FROM GameEntity g ORDER BY g.id DESC")
	Page<GameEntity> findAllPaging(Pageable pageable);
}

