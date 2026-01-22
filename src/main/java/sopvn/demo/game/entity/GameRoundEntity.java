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
    // Bảng này trong SQL không có created_at/updated_at chuẩn của BaseEntity 
    // mà dùng opened_at, settled_at -> Map thủ công ID.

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