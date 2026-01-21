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

    @Column(name = "leaderboard_id")
    private Long leaderboardId;

    @Column(name = "user_id")
    private Long userId;
}