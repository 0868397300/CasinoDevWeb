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

    public BetEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public BetEntity(Long id, GameRoundEntity round, UserEntity user, Long totalStake, String status,
			LocalDateTime placedAt, LocalDateTime settledAt, String clientRequestId, List<BetItemEntity> items) {
		super();
		this.id = id;
		this.round = round;
		this.user = user;
		this.totalStake = totalStake;
		this.status = status;
		this.placedAt = placedAt;
		this.settledAt = settledAt;
		this.clientRequestId = clientRequestId;
		this.items = items;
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

	public UserEntity getUser() {
		return user;
	}

	public void setUser(UserEntity user) {
		this.user = user;
	}

	public Long getTotalStake() {
		return totalStake;
	}

	public void setTotalStake(Long totalStake) {
		this.totalStake = totalStake;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public LocalDateTime getPlacedAt() {
		return placedAt;
	}

	public void setPlacedAt(LocalDateTime placedAt) {
		this.placedAt = placedAt;
	}

	public LocalDateTime getSettledAt() {
		return settledAt;
	}

	public void setSettledAt(LocalDateTime settledAt) {
		this.settledAt = settledAt;
	}

	public String getClientRequestId() {
		return clientRequestId;
	}

	public void setClientRequestId(String clientRequestId) {
		this.clientRequestId = clientRequestId;
	}

	public List<BetItemEntity> getItems() {
		return items;
	}

	public void setItems(List<BetItemEntity> items) {
		this.items = items;
	}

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