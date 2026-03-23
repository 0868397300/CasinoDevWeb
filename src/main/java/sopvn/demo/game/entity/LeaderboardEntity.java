package sopvn.demo.game.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;

@Entity
@Table(name = "leaderboards", schema = "game")
@Data
public class LeaderboardEntity {

    public LeaderboardEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public LeaderboardEntity(Long id, String scope, GameEntity game, LocalDate periodStart, LocalDate periodEnd,
			List<LeaderboardEntryEntity> entries) {
		super();
		this.id = id;
		this.scope = scope;
		this.game = game;
		this.periodStart = periodStart;
		this.periodEnd = periodEnd;
		this.entries = entries;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public String getScope() {
		return scope;
	}

	public void setScope(String scope) {
		this.scope = scope;
	}

	public GameEntity getGame() {
		return game;
	}

	public void setGame(GameEntity game) {
		this.game = game;
	}

	public LocalDate getPeriodStart() {
		return periodStart;
	}

	public void setPeriodStart(LocalDate periodStart) {
		this.periodStart = periodStart;
	}

	public LocalDate getPeriodEnd() {
		return periodEnd;
	}

	public void setPeriodEnd(LocalDate periodEnd) {
		this.periodEnd = periodEnd;
	}

	public List<LeaderboardEntryEntity> getEntries() {
		return entries;
	}

	public void setEntries(List<LeaderboardEntryEntity> entries) {
		this.entries = entries;
	}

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
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate periodStart;

    @Column(name = "period_end", nullable = false)
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate periodEnd;

    // Quan hệ 1-N để lấy danh sách user trong bảng này
    @OneToMany(mappedBy = "leaderboard", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<LeaderboardEntryEntity> entries;
}