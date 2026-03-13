package sopvn.demo.game.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.io.Serializable;

@Embeddable
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LeaderboardEntryId implements Serializable {

    public LeaderboardEntryId() {
		super();
		// TODO Auto-generated constructor stub
	}

	public LeaderboardEntryId(Long leaderboardId, Long userId) {
		super();
		this.leaderboardId = leaderboardId;
		this.userId = userId;
	}

	public Long getLeaderboardId() {
		return leaderboardId;
	}

	public void setLeaderboardId(Long leaderboardId) {
		this.leaderboardId = leaderboardId;
	}

	public Long getUserId() {
		return userId;
	}

	public void setUserId(Long userId) {
		this.userId = userId;
	}

	@Column(name = "leaderboard_id")
    private Long leaderboardId;

    @Column(name = "user_id")
    private Long userId;
}