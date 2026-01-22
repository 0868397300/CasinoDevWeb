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