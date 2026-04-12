package sopvn.demo.game.crash.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "crash_rounds", schema = "game")
public class CrashRound {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "round_id", nullable = false)
    private Long roundId;               // liên kết với game_rounds.id

    @Column(name = "crash_point", precision = 18, scale = 4, nullable = false)
    private BigDecimal crashPoint;

    @Column(name = "hash", length = 128, nullable = false)
    private String hash;

    @Column(name = "seed", length = 128)
    private String seed;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "crashed_at")
    private LocalDateTime crashedAt;

    @Column(name = "is_completed", nullable = false)
    private Boolean isCompleted = false;

    // Getter & Setter (giữ nguyên như trước)
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getRoundId() { return roundId; }
    public void setRoundId(Long roundId) { this.roundId = roundId; }

    public BigDecimal getCrashPoint() { return crashPoint; }
    public void setCrashPoint(BigDecimal crashPoint) { this.crashPoint = crashPoint; }

    public String getHash() { return hash; }
    public void setHash(String hash) { this.hash = hash; }

    public String getSeed() { return seed; }
    public void setSeed(String seed) { this.seed = seed; }

    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }

    public LocalDateTime getCrashedAt() { return crashedAt; }
    public void setCrashedAt(LocalDateTime crashedAt) { this.crashedAt = crashedAt; }

    public Boolean getCompleted() { return isCompleted; }
    public void setCompleted(Boolean completed) { this.isCompleted = completed; }
}