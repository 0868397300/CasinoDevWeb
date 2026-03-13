package sopvn.demo.game.entity;

import jakarta.persistence.*;
import lombok.Data;
import sopvn.demo.core.entity.UserEntity;

@Entity
@Table(name = "leaderboard_entries", schema = "game")
@Data
public class LeaderboardEntryEntity {

    public LeaderboardEntryEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public LeaderboardEntryEntity(LeaderboardEntryId id, LeaderboardEntity leaderboard, UserEntity user, Long score,
			Integer rank) {
		super();
		this.id = id;
		this.leaderboard = leaderboard;
		this.user = user;
		this.score = score;
		this.rank = rank;
	}

	public LeaderboardEntryId getId() {
		return id;
	}

	public void setId(LeaderboardEntryId id) {
		this.id = id;
	}

	public LeaderboardEntity getLeaderboard() {
		return leaderboard;
	}

	public void setLeaderboard(LeaderboardEntity leaderboard) {
		this.leaderboard = leaderboard;
	}

	public UserEntity getUser() {
		return user;
	}

	public void setUser(UserEntity user) {
		this.user = user;
	}

	public Long getScore() {
		return score;
	}

	public void setScore(Long score) {
		this.score = score;
	}

	public Integer getRank() {
		return rank;
	}

	public void setRank(Integer rank) {
		this.rank = rank;
	}

	@EmbeddedId
    private LeaderboardEntryId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("leaderboardId") // Map phần 'leaderboardId' của khóa chính với object này
    @JoinColumn(name = "leaderboard_id", nullable = false)
    private LeaderboardEntity leaderboard;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("userId") // Map phần 'userId' của khóa chính với object này
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @Column(name = "score",nullable = false)
    private Long score;

    @Column(name = "rank",nullable = false)
    private Integer rank;
}