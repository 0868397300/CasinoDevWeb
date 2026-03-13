package sopvn.demo.game.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import sopvn.demo.game.entity.GameTagMapEntity;

public interface GameTagMapRepository extends JpaRepository<GameTagMapEntity, GameTagMapEntity.GameTagMapId> {

    boolean existsByGameTag_Id(Long id);

}
