package sopvn.demo.game.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import sopvn.demo.game.entity.GameProviderEntity;

public interface GameProviderRepository extends JpaRepository<GameProviderEntity, Long>{
	@Query("SELECT g FROM GameProviderEntity g ORDER BY g.id DESC")
	Page<GameProviderEntity> findAllPaging(Pageable pageable);
}
