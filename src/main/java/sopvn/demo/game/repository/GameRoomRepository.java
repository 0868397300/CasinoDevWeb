package sopvn.demo.game.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sopvn.demo.game.entity.GameRoomEntity;

public interface GameRoomRepository extends JpaRepository<GameRoomEntity, Long> {
	@Query("SELECT g FROM GameRoomEntity g WHERE g.game.Id = :gameId ORDER BY g.id DESC")
	Page<GameRoomEntity> findGameRoomByGameIdPaging(@Param("gameId") Long gameId, Pageable pageable);

	@Query("""
			    SELECT COUNT(g) > 0
			    FROM GameRoomEntity g
			    WHERE LOWER(REPLACE(g.roomCode,' ','')) = LOWER(REPLACE(:roomCode,' ',''))
			    AND g.id <> :id
			""")
	boolean existsCodeIgnoreSpaceAndIdNot(@Param("roomCode") String roomCode, @Param("id") Long id);

// CHECK NAME IGNORE SPACE + IGNORE CURRENT ID
	@Query("""
			    SELECT COUNT(g) > 0
			    FROM GameRoomEntity g
			    WHERE LOWER(REPLACE(g.name,' ','')) = LOWER(REPLACE(:name,' ',''))
			    AND g.id <> :id
			""")
	boolean existsNameIgnoreSpaceAndIdNot(@Param("name") String name, @Param("id") Long id);

	@Query("SELECT COUNT(g) > 0 FROM GameRoomEntity g WHERE LOWER(REPLACE(g.roomCode,' ','')) = LOWER(REPLACE(:roomCode,' ',''))")
	boolean existsCodeIgnoreSpace(@Param("roomCode") String code);

	@Query("SELECT COUNT(g) > 0 FROM GameRoomEntity g WHERE LOWER(REPLACE(g.name,' ','')) = LOWER(REPLACE(:name,' ',''))")
	boolean existsNameIgnoreSpace(@Param("name") String name);

	@Query("""
			select count(fr) > 0
			from FishRoomEntity fr
			where fr.gameRoom.id = :gameRoomId
			""")
	boolean existsFishRoomConfigByGameRoomId(@Param("gameRoomId") Long gameRoomId);
}