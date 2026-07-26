package sopvn.demo.game.repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import sopvn.demo.game.entity.LeaderboardEntity;

public interface LeaderBoardRepository extends JpaRepository<LeaderboardEntity, Long> {
	@Query("""
			    SELECT COUNT(g) > 0
			    FROM LeaderboardEntity g
			    WHERE LOWER(REPLACE(g.scope,' ','')) = LOWER(REPLACE(:scope,' ',''))
			    AND g.id <> :id
			""")
	boolean existsScopeIgnoreSpaceAndIdNot(@Param("scope") String scope, @Param("id") Long id);

	// CHECK CODE IGNORE SPACE
	@Query("SELECT COUNT(g) > 0 FROM LeaderboardEntity g WHERE LOWER(REPLACE(g.scope,' ','')) = LOWER(REPLACE(:scope,' ',''))")
	boolean existsScopeIgnoreSpace(@Param("scope") String code);
	//paging
	@Query("SELECT g FROM LeaderboardEntity g WHERE g.game.id = :gameId ORDER BY g.periodStart DESC, g.periodEnd DESC")
	Page<LeaderboardEntity> findTopLeaderBoard(@Param("gameId") Long gameId, Pageable pageable);
	//add leaderboard
	@Query("""
		    SELECT COUNT(l) > 0
		    FROM LeaderboardEntity l
		    WHERE l.game.id = :gameId
		      AND l.scope = :scope
		      AND NOT (
		          l.periodEnd <= :start OR
		          l.periodStart >= :end
		      )
		""")
		boolean existsOverlap(
		    @Param("gameId") Long gameId,
		    @Param("scope") String scope,
		    @Param("start") LocalDate start,
		    @Param("end") LocalDate end
		);
	//Update leaderboard
	@Query("""
		    SELECT COUNT(l) > 0
		    FROM LeaderboardEntity l
		    WHERE l.game.id = :gameId
		      AND l.scope = :scope
		      AND l.id <> :id
		      AND NOT (
		          l.periodEnd < :start OR
		          l.periodStart > :end
		      )
		""")
		boolean existsOverlapForUpdate(
		    @Param("gameId") Long gameId,
		    @Param("scope") String scope,
		    @Param("start") LocalDate start,
		    @Param("end") LocalDate end,
		    @Param("id") Long id
		);
	@Query("""
		    SELECT l
		    FROM LeaderboardEntity l
		    JOIN FETCH l.game g
		    WHERE UPPER(TRIM(l.scope)) = :scope
		      AND g.code = :gameCode
		      AND l.periodStart <= :currentDate
		      AND l.periodEnd > :currentDate
		    ORDER BY
		        l.periodStart DESC,
		        l.id DESC
		    """)
		List<LeaderboardEntity> findCurrentLeaderboard(
		        @Param("scope") String scope,
		        @Param("gameCode") String gameCode,
		        @Param("currentDate") LocalDate currentDate,
		        Pageable pageable
		);
}