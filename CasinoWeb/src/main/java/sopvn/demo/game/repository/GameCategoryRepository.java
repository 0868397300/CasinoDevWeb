package sopvn.demo.game.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import sopvn.demo.game.entity.GameCategoryEntity;

public interface GameCategoryRepository extends JpaRepository<GameCategoryEntity, Long>{
	@Query("SELECT g FROM GameCategoryEntity g ORDER BY g.id DESC")
	Page<GameCategoryEntity> findAllPaging(Pageable pageable);
}
