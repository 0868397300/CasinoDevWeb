package sopvn.demo.game.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;
import java.time.LocalDateTime;

@Entity
@Table(name = "game_rounds", schema = "game",
       uniqueConstraints = {
           @UniqueConstraint(columnNames = {"game_id", "round_no"}) 
       })
@Data
@NoArgsConstructor
@AllArgsConstructor
public class GameRoundEntity {
    public GameRoundEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public GameRoundEntity(Long id, GameEntity game, GameRoomEntity room, Long roundNo, String status,
			LocalDateTime openedAt, LocalDateTime closeBetsAt, LocalDateTime settledAt, String outcomeJson) {
		super();
		this.id = id;
		this.game = game;
		this.room = room;
		this.roundNo = roundNo;
		this.status = status;
		this.openedAt = openedAt;
		this.closeBetsAt = closeBetsAt;
		this.settledAt = settledAt;
		this.outcomeJson = outcomeJson;
	}

	// Bảng này trong SQL không có created_at/updated_at chuẩn của BaseEntity 
    // mà dùng opened_at, settled_at -> Map thủ công ID.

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

	public GameRoomEntity getRoom() {
		return room;
	}

	public void setRoom(GameRoomEntity room) {
		this.room = room;
	}

	public Long getRoundNo() {
		return roundNo;
	}

	public void setRoundNo(Long roundNo) {
		this.roundNo = roundNo;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public LocalDateTime getOpenedAt() {
		return openedAt;
	}

	public void setOpenedAt(LocalDateTime openedAt) {
		this.openedAt = openedAt;
	}

	public LocalDateTime getCloseBetsAt() {
		return closeBetsAt;
	}

	public void setCloseBetsAt(LocalDateTime closeBetsAt) {
		this.closeBetsAt = closeBetsAt;
	}

	public LocalDateTime getSettledAt() {
		return settledAt;
	}

	public void setSettledAt(LocalDateTime settledAt) {
		this.settledAt = settledAt;
	}

	public String getOutcomeJson() {
		return outcomeJson;
	}

	public void setOutcomeJson(String outcomeJson) {
		this.outcomeJson = outcomeJson;
	}

	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "game_id", nullable = false)
    private GameEntity game;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_id")
    private GameRoomEntity room; // Link tới GameRoom nếu có

    @Column(name = "round_no", nullable = false)
    private Long roundNo;

    @Column(name = "status",nullable = false, length = 20)
    @ColumnDefault("'OPEN'")
    private String status; // OPEN, BETTING, SETTLED

    @Column(name = "opened_at", nullable = false)
    private LocalDateTime openedAt;

    @Column(name = "close_bets_at")
    private LocalDateTime closeBetsAt;

    @Column(name = "settled_at")
    private LocalDateTime settledAt;

    @Column(name = "outcome_json", columnDefinition = "nvarchar(max)")
    private String outcomeJson;
}