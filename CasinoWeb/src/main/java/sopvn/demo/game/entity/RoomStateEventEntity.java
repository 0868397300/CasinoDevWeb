package sopvn.demo.game.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import java.time.LocalDateTime;

@Entity
@Table(name = "room_state_events", schema = "game")
@Data
@EntityListeners(AuditingEntityListener.class)
public class RoomStateEventEntity {

    public RoomStateEventEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public RoomStateEventEntity(Long id, GameRoomEntity room, GameRoundEntity round, String eventType,
			String payloadJson, LocalDateTime createdAt) {
		super();
		this.id = id;
		this.room = room;
		this.round = round;
		this.eventType = eventType;
		this.payloadJson = payloadJson;
		this.createdAt = createdAt;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public GameRoomEntity getRoom() {
		return room;
	}

	public void setRoom(GameRoomEntity room) {
		this.room = room;
	}

	public GameRoundEntity getRound() {
		return round;
	}

	public void setRound(GameRoundEntity round) {
		this.round = round;
	}

	public String getEventType() {
		return eventType;
	}

	public void setEventType(String eventType) {
		this.eventType = eventType;
	}

	public String getPayloadJson() {
		return payloadJson;
	}

	public void setPayloadJson(String payloadJson) {
		this.payloadJson = payloadJson;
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

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_id", nullable = false)
    private GameRoomEntity room;

    // Có thể null nếu event xảy ra khi chưa bắt đầu ván (ví dụ: SHUFFLE_DECK)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "round_id")
    private GameRoundEntity round;

    @Column(name = "event_type", nullable = false, length = 30)
    private String eventType; // DEAL_CARD, PLAYER_BET, END_ROUND

    @Column(name = "payload_json", columnDefinition = "nvarchar(max)")
    private String payloadJson;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}