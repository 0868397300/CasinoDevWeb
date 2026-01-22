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

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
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