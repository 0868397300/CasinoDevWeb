package sopvn.demo.game.repository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import sopvn.demo.game.entity.GameTagEntity;

public interface GameTagRepository extends JpaRepository<GameTagEntity, Integer>{
	boolean existsByCodeIgnoreCase(String code);
	boolean existsByNameIgnoreCase(String name);
	@Query("SELECT g FROM GameTagEntity g ORDER BY g.id DESC")
	Page<GameTagEntity> findAllPaging(Pageable pageble);
}
