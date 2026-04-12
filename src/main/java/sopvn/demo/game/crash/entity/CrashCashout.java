package sopvn.demo.game.crash.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "crash_cashouts", schema = "game")
public class CrashCashout {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "crash_round_id", nullable = false)
    private Long crashRoundId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "bet_id", nullable = false)
    private Long betId;

    @Column(name = "cashout_multiplier", precision = 18, scale = 4, nullable = false)
    private BigDecimal cashoutMultiplier;

    @Column(name = "cashout_amount", nullable = false)
    private Long cashoutAmount;

    @Column(name = "cashout_at", nullable = false)
    private LocalDateTime cashoutAt;

    // ==================== GETTER & SETTER ====================
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCrashRoundId() { return crashRoundId; }
    public void setCrashRoundId(Long crashRoundId) { this.crashRoundId = crashRoundId; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public Long getBetId() { return betId; }
    public void setBetId(Long betId) { this.betId = betId; }

    public BigDecimal getCashoutMultiplier() { return cashoutMultiplier; }
    public void setCashoutMultiplier(BigDecimal cashoutMultiplier) { this.cashoutMultiplier = cashoutMultiplier; }

    public Long getCashoutAmount() { return cashoutAmount; }
    public void setCashoutAmount(Long cashoutAmount) { this.cashoutAmount = cashoutAmount; }

    public LocalDateTime getCashoutAt() { return cashoutAt; }
    public void setCashoutAt(LocalDateTime cashoutAt) { this.cashoutAt = cashoutAt; }
}