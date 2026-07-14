package sopvn.demo.game.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import sopvn.demo.game.entity.FishRoomEntity;
import sopvn.demo.game.entity.GameProviderEntity;

public interface FishRoomRepository extends JpaRepository<FishRoomEntity, Long> {
	@Query("""
			    SELECT COUNT(g) > 0
			    FROM FishRoomEntity g
			    WHERE LOWER(REPLACE(g.sceneCode,' ','')) = LOWER(REPLACE(:sceneCode,' ',''))
			    AND g.id <> :id
			""")
	boolean existsSceneCodeIgnoreSpaceAndIdNot(@Param("sceneCode") String sceneCode, @Param("id") Long id);


	@Query("""
			    SELECT COUNT(g) > 0
			    FROM FishRoomEntity g
			    WHERE LOWER(REPLACE(g.sceneName,' ','')) = LOWER(REPLACE(:sceneName,' ',''))
			    AND g.id <> :id
			""")
	boolean existsSceneNameIgnoreSpaceAndIdNot(@Param("sceneName") String sceneName, @Param("id") Long id);


	@Query("SELECT COUNT(g) > 0 FROM FishRoomEntity g WHERE LOWER(REPLACE(g.sceneCode,' ','')) = LOWER(REPLACE(:sceneCode,' ',''))")
	boolean existsSceneCodeIgnoreSpace(@Param("sceneCode") String sceneCode);

	@Query("SELECT COUNT(g) > 0 FROM FishRoomEntity g WHERE LOWER(REPLACE(g.sceneName,' ','')) = LOWER(REPLACE(:sceneName,' ',''))")
	boolean existsSceneNameIgnoreSpace(@Param("sceneName") String sceneName);
	@Query("SELECT g FROM FishRoomEntity g WHERE g.gameRoom.id = :gameRoomId")
	FishRoomEntity findByGameRoomId(@Param("gameRoomId") long gameRoomId);
}
