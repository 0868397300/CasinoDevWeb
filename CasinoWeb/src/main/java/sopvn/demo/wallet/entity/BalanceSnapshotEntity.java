package sopvn.demo.wallet.entity;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "balance_snapshots", schema = "wallet",
       uniqueConstraints = {
           @UniqueConstraint(name = "UX_balance_snapshots_day", columnNames = {"wallet_id", "as_of_date"})
       })
@Data
@EntityListeners(AuditingEntityListener.class)
public class BalanceSnapshotEntity {

    public BalanceSnapshotEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public BalanceSnapshotEntity(Long id, WalletEntity wallet, LocalDate asOfDate, Long availableBalance,
			Long heldBalance, LocalDateTime createdAt) {
		super();
		this.id = id;
		this.wallet = wallet;
		this.asOfDate = asOfDate;
		this.availableBalance = availableBalance;
		this.heldBalance = heldBalance;
		this.createdAt = createdAt;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public WalletEntity getWallet() {
		return wallet;
	}

	public void setWallet(WalletEntity wallet) {
		this.wallet = wallet;
	}

	public LocalDate getAsOfDate() {
		return asOfDate;
	}

	public void setAsOfDate(LocalDate asOfDate) {
		this.asOfDate = asOfDate;
	}

	public Long getAvailableBalance() {
		return availableBalance;
	}

	public void setAvailableBalance(Long availableBalance) {
		this.availableBalance = availableBalance;
	}

	public Long getHeldBalance() {
		return heldBalance;
	}

	public void setHeldBalance(Long heldBalance) {
		this.heldBalance = heldBalance;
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

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "wallet_id", nullable = false)
    private WalletEntity wallet;

    @Column(name = "as_of_date", nullable = false)
    private LocalDate asOfDate;

    @Column(name = "available_balance", nullable = false)
    private Long availableBalance;

    @Column(name = "held_balance", nullable = false)
    private Long heldBalance;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}