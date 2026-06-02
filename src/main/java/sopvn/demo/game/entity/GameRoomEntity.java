package sopvn.demo.game.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import java.time.LocalDateTime;

@Entity
@Table(name = "game_rooms", schema = "game",
       uniqueConstraints = @UniqueConstraint(columnNames = {"game_id", "room_code"}))
@Data
@EntityListeners(AuditingEntityListener.class)
public class GameRoomEntity {

    public GameRoomEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public GameRoomEntity(Long id, GameEntity game, String roomCode, String name, String status, String mode,
			Long minBet, Long maxBet, Integer maxPlayers, LocalDateTime createdAt) {
		super();
		this.id = id;
		this.game = game;
		this.roomCode = roomCode;
		this.name = name;
		this.status = status;
		this.mode = mode;
		this.minBet = minBet;
		this.maxBet = maxBet;
		this.maxPlayers = maxPlayers;
		this.createdAt = createdAt;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public GameEntity getGame() {
		return game;
	}

	public void setGame(GameEntity game) {
		this.game = game;
	}

	public String getRoomCode() {
		return roomCode;
	}

	public void setRoomCode(String roomCode) {
		this.roomCode = roomCode;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public String getMode() {
		return mode;
	}

	public void setMode(String mode) {
		this.mode = mode;
	}

	public Long getMinBet() {
		return minBet;
	}

	public void setMinBet(Long minBet) {
		this.minBet = minBet;
	}

	public Long getMaxBet() {
		return maxBet;
	}

	public void setMaxBet(Long maxBet) {
		this.maxBet = maxBet;
	}

	public Integer getMaxPlayers() {
		return maxPlayers;
	}

	public void setMaxPlayers(Integer maxPlayers) {
		this.maxPlayers = maxPlayers;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "game_id", nullable = false)
    private GameEntity game;

    @Column(name = "room_code", nullable = false, length = 50)
    private String roomCode;

    @Column(name = "name",nullable = false, length = 120)
    private String name;

    @Column(name = "status",nullable = false, length = 20)
    @ColumnDefault("'ACTIVE'")
    private String status;

    @Column(name = "mode",nullable = false, length = 10)
    @ColumnDefault("'CHIP'")
    private String mode;

    @Column(name = "min_bet", nullable = false)
    @ColumnDefault("10")
    private Long minBet;

    @Column(name = "max_bet", nullable = false)
    @ColumnDefault("10000")
    private Long maxBet;

    @Column(name = "max_players", nullable = false)
    @ColumnDefault("50")
    private Integer maxPlayers;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}