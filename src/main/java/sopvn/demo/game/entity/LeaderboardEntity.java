package sopvn.demo.game.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

@Entity
@Table(name = "leaderboards", schema = "game")
@Data
public class LeaderboardEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "scope",nullable = false, length = 20)
    private String scope; // DAILY, WEEKLY, MONTHLY

    // Game có thể null (nếu là BXH chung toàn hệ thống)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "game_id") 
    private GameEntity game;

    @Column(name = "period_start", nullable = false)
    private LocalDate periodStart;

    @Column(name = "period_end", nullable = false)
    private LocalDate periodEnd;

    // Quan hệ 1-N để lấy danh sách user trong bảng này
    @OneToMany(mappedBy = "leaderboard", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<LeaderboardEntryEntity> entries;
}