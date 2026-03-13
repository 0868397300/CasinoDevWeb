package sopvn.demo.game.entity; // 1. Đổi package sang game

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import sopvn.demo.core.entity.UserEntity; // 2. Import User từ Core

import java.time.LocalDateTime;

@Entity
@Table(name = "game_sessions", schema = "game")
@Data
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor
@AllArgsConstructor
public class GameSessionEntity {

    public GameSessionEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public GameSessionEntity(Long id, UserEntity user, GameEntity game, String mode, String status,
			LocalDateTime startedAt, LocalDateTime endedAt) {
		super();
		this.id = id;
		this.user = user;
		this.game = game;
		this.mode = mode;
		this.status = status;
		this.startedAt = startedAt;
		this.endedAt = endedAt;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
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

	public String getMode() {
		return mode;
	}

	public void setMode(String mode) {
		this.mode = mode;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public LocalDateTime getStartedAt() {
		return startedAt;
	}

	public void setStartedAt(LocalDateTime startedAt) {
		this.startedAt = startedAt;
	}

	public LocalDateTime getEndedAt() {
		return endedAt;
	}

	public void setEndedAt(LocalDateTime endedAt) {
		this.endedAt = endedAt;
	}

	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    // Vì GameEntity và GameSessionEntity giờ ĐÃ Ở CÙNG PACKAGE 
    // nên không cần import GameEntity nữa.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "game_id", nullable = false)
    private GameEntity game; 

    @Column(name = "mode", nullable = false, length = 10)
    private String mode; // DEMO, CHIP

    @Column(name = "status", nullable = false, length = 10)
    @ColumnDefault("'STARTED'")
    private String status = "STARTED"; // STARTED, ENDED

    @CreatedDate
    @Column(name = "started_at", nullable = false, updatable = false)
    private LocalDateTime startedAt;

    @Column(name = "ended_at")
    private LocalDateTime endedAt;
}