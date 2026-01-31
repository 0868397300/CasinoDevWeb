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

    public UserRecentGameEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public UserRecentGameEntity(UserRecentGameId id, UserEntity user, GameEntity game, LocalDateTime lastPlayedAt) {
		super();
		this.id = id;
		this.user = user;
		this.game = game;
		this.lastPlayedAt = lastPlayedAt;
	}

	public UserRecentGameId getId() {
		return id;
	}

	public void setId(UserRecentGameId id) {
		this.id = id;
	}

	public UserEntity getUser() {
		return user;
	}

	public void setUser(UserEntity user) {
		this.user = user;
	}

	public GameEntity getGame() {
		return game;
	}

	public void setGame(GameEntity game) {
		this.game = game;
	}

	public LocalDateTime getLastPlayedAt() {
		return lastPlayedAt;
	}

	public void setLastPlayedAt(LocalDateTime lastPlayedAt) {
		this.lastPlayedAt = lastPlayedAt;
	}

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