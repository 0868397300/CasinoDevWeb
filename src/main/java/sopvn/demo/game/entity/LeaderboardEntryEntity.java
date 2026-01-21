package sopvn.demo.game.entity;

import jakarta.persistence.*;
import lombok.Data;
import sopvn.demo.core.entity.UserEntity;

@Entity
@Table(name = "leaderboard_entries", schema = "game")
@Data
public class LeaderboardEntryEntity {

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