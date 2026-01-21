package sopvn.demo.game.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;
import sopvn.demo.core.entity.UserEntity; // Import User từ Core

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "bets", schema = "game",
       uniqueConstraints = {
           @UniqueConstraint(name = "UX_bets_user_clientreq", columnNames = {"user_id", "client_request_id"})
       })
@Data
public class BetEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "round_id", nullable = false)
    private GameRoundEntity round;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @Column(name = "total_stake", nullable = false)
    private Long totalStake;

    @Column(name = "status",nullable = false, length = 20)
    @ColumnDefault("'PLACED'")
    private String status; // PLACED, SETTLED

    @Column(name = "placed_at", nullable = false)
    private LocalDateTime placedAt;

    @Column(name = "settled_at")
    private LocalDateTime settledAt;

    @Column(name = "client_request_id", nullable = false, length = 80)
    private String clientRequestId;

    // Quan hệ 1-N: Một vé cược có thể có nhiều mục cược (Bet Items)
    @OneToMany(mappedBy = "bet", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<BetItemEntity> items = new ArrayList<>();
}