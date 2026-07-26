package sopvn.demo.game.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import sopvn.demo.game.dto.LeaderboardEntryRowDto;
import sopvn.demo.game.entity.LeaderboardEntryEntity;
import sopvn.demo.game.entity.LeaderboardEntryId;

public interface LeaderBoardEntryRepository extends JpaRepository<LeaderboardEntryEntity, LeaderboardEntryId>{
	@Query("SELECT g FROM LeaderboardEntryEntity g " +
		       "JOIN FETCH g.user " +
		       "WHERE g.leaderboard.id = :leaderboardId " +
		       "ORDER BY g.score DESC")
		Page<LeaderboardEntryEntity> findAllPaging(@Param("leaderboardId") long leaderboardId, Pageable page);
	  /**
     * Lấy danh sách người chơi của một leaderboard,
     * sắp xếp theo hạng tăng dần.
     */
    @Query("""
        SELECT new sopvn.demo.game.dto.LeaderboardEntryRowDto(
            e.user.id,
            e.user.username,
            e.score,
            e.rank
        )
        FROM LeaderboardEntryEntity e
        WHERE e.leaderboard.id = :leaderboardId
        ORDER BY
            e.rank ASC,
            e.score DESC,
            e.user.id ASC
        """)
    List<LeaderboardEntryRowDto> findTopRows(
            @Param("leaderboardId") Long leaderboardId,
            Pageable pageable
    );

    /**
     * Lấy hạng của người dùng đang đăng nhập,
     * kể cả khi người đó không nằm trong Top 10.
     */
    @Query("""
        SELECT new sopvn.demo.game.dto.LeaderboardEntryRowDto(
            e.user.id,
            e.user.username,
            e.score,
            e.rank
        )
        FROM LeaderboardEntryEntity e
        WHERE e.leaderboard.id = :leaderboardId
          AND e.user.id = :userId
        """)
    Optional<LeaderboardEntryRowDto> findUserRank(
            @Param("leaderboardId") Long leaderboardId,
            @Param("userId") Long userId
    );
}
