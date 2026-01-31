package sopvn.demo.game.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import java.time.LocalDateTime;

@Entity
@Table(name = "game_results", schema = "game")
@Data
@EntityListeners(AuditingEntityListener.class)
public class GameResultEntity {

    public GameResultEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public GameResultEntity(Long id, GameRoundEntity round, String resultHash, String rngSeed,
			LocalDateTime createdAt) {
		super();
		this.id = id;
		this.round = round;
		this.resultHash = resultHash;
		this.rngSeed = rngSeed;
		this.createdAt = createdAt;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public GameRoundEntity getRound() {
		return round;
	}

	public void setRound(GameRoundEntity round) {
		this.round = round;
	}

	public String getResultHash() {
		return resultHash;
	}

	public void setResultHash(String resultHash) {
		this.resultHash = resultHash;
	}

	public String getRngSeed() {
		return rngSeed;
	}

	public void setRngSeed(String rngSeed) {
		this.rngSeed = rngSeed;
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

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "round_id", nullable = false, unique = true)
    private GameRoundEntity round;

    @Column(name = "result_hash", nullable = false, length = 128)
    private String resultHash;

    @Column(name = "rng_seed", length = 128)
    private String rngSeed;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}