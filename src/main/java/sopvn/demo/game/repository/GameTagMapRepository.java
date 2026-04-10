package sopvn.demo.game.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.transaction.Transactional;
import sopvn.demo.game.entity.GameTagMapEntity;

public interface GameTagMapRepository extends JpaRepository<GameTagMapEntity, GameTagMapEntity.GameTagMapId> {

    boolean existsByGameTag_Id(Long id);
    @Query("SELECT g FROM GameTagMapEntity g " +
    	       "JOIN FETCH g.game " + 
    	       "JOIN FETCH g.gameTag " +
    	       "WHERE g.id.gameId = :gameId")
    	Page<GameTagMapEntity> findGameTagMap(@Param("gameId") Long gameId, Pageable pageable);
    @Transactional 
    @Modifying  
    @Query("DELETE FROM GameTagMapEntity g WHERE g.id.tagId = :tagId")
    int deleteByTagId(@Param("tagId") Long tagId);
    boolean existsByGame_IdAndGameTag_Id(Long gameId, Long tagId);
}
