package sopvn.demo.game.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.ColumnDefault;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "jackpot_pools", schema = "game",
       uniqueConstraints = @UniqueConstraint(name = "UX_jackpot_pools_game", columnNames = "game_id"))
@Data
@EntityListeners(AuditingEntityListener.class)
public class JackpotPoolEntity {

    public JackpotPoolEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public JackpotPoolEntity(Long id, GameEntity game, Long poolBalance, BigDecimal contributionRate,
			LocalDateTime lastWonAt, LocalDateTime updatedAt) {
		super();
		this.id = id;
		this.game = game;
		this.poolBalance = poolBalance;
		this.contributionRate = contributionRate;
		this.lastWonAt = lastWonAt;
		this.updatedAt = updatedAt;
	}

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

	public Long getPoolBalance() {
		return poolBalance;
	}

	public void setPoolBalance(Long poolBalance) {
		this.poolBalance = poolBalance;
	}

	public BigDecimal getContributionRate() {
		return contributionRate;
	}

	public void setContributionRate(BigDecimal contributionRate) {
		this.contributionRate = contributionRate;
	}

	public LocalDateTime getLastWonAt() {
		return lastWonAt;
	}

	public void setLastWonAt(LocalDateTime lastWonAt) {
		this.lastWonAt = lastWonAt;
	}

	public LocalDateTime getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(LocalDateTime updatedAt) {
		this.updatedAt = updatedAt;
	}

	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "game_id", nullable = false)
    private GameEntity game;

    @Column(name = "pool_balance", nullable = false)
    @ColumnDefault("0")
    private Long poolBalance; // Số chip hiện có trong hũ

    @Column(name = "contribution_rate", nullable = false, precision = 18, scale = 6)
    @ColumnDefault("0.010000")
    private BigDecimal contributionRate; // Tỷ lệ trích phế vào hũ (vd: 1%)

    @Column(name = "last_won_at")
    private LocalDateTime lastWonAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}