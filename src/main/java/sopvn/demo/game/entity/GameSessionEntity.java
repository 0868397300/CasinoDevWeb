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