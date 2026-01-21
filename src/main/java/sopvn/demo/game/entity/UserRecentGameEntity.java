package sopvn.demo.game.entity;

import jakarta.persistence.*;
import lombok.*;
import sopvn.demo.core.entity.UserEntity;
import java.io.Serializable;
import java.time.LocalDateTime;

@Entity
@Table(name = "user_recent_games", schema = "game")
@Data
public class UserRecentGameEntity {

    @EmbeddedId
    private UserRecentGameId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("userId")
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("gameId")
    @JoinColumn(name = "game_id", nullable = false)
    private GameEntity game;

    @Column(name = "last_played_at", nullable = false)
    private LocalDateTime lastPlayedAt;

    // --- Class ID nội bộ ---
    @Embeddable
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UserRecentGameId implements Serializable {
        @Column(name = "user_id")
        private Long userId;
        
        @Column(name = "game_id")
        private Long gameId;
    }
}