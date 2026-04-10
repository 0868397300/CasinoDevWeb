package sopvn.demo.game.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import sopvn.demo.game.entity.LeaderboardEntryEntity;
import sopvn.demo.game.entity.LeaderboardEntryId;

public interface LeaderBoardEntryRepository extends JpaRepository<LeaderboardEntryEntity, LeaderboardEntryId>{
	@Query("SELECT g FROM LeaderboardEntryEntity g " +
		       "JOIN FETCH g.user " +
		       "WHERE g.leaderboard.id = :leaderboardId " +
		       "ORDER BY g.score DESC")
		Page<LeaderboardEntryEntity> findAllPaging(@Param("leaderboardId") long leaderboardId, Pageable page);
}
