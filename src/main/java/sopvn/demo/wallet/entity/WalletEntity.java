package sopvn.demo.wallet.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import sopvn.demo.core.entity.UserEntity; // Import User từ Core

import java.time.LocalDateTime;

@Entity
@Table(name = "wallets", schema = "wallet",
       uniqueConstraints = {
           @UniqueConstraint(name = "UX_wallets_user_currency", columnNames = {"user_id", "currency_code"})
       })
@Data
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor
@AllArgsConstructor
public class WalletEntity {

    public WalletEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public WalletEntity(Long id, UserEntity user, String currencyCode, Long availableBalance, Long heldBalance,
			Long lifetimeEarned, LocalDateTime updatedAt, byte[] rv) {
		super();
		this.id = id;
		this.user = user;
		this.currencyCode = currencyCode;
		this.availableBalance = availableBalance;
		this.heldBalance = heldBalance;
		this.lifetimeEarned = lifetimeEarned;
		this.updatedAt = updatedAt;
		this.rv = rv;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public UserEntity getUser() {
		return user;
	}

	public void setUser(UserEntity user) {
		this.user = user;
	}

	public String getCurrencyCode() {
		return currencyCode;
	}

	public void setCurrencyCode(String currencyCode) {
		this.currencyCode = currencyCode;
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

	public Long getLifetimeEarned() {
		return lifetimeEarned;
	}

	public void setLifetimeEarned(Long lifetimeEarned) {
		this.lifetimeEarned = lifetimeEarned;
	}

	public LocalDateTime getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(LocalDateTime updatedAt) {
		this.updatedAt = updatedAt;
	}

	public byte[] getRv() {
		return rv;
	}

	public void setRv(byte[] rv) {
		this.rv = rv;
	}

	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @Column(name = "currency_code", nullable = false, length = 10)
    @ColumnDefault("'CHIP'")
    private String currencyCode = "CHIP";

    @Column(name = "available_balance", nullable = false)
    @ColumnDefault("0")
    private Long availableBalance = 0L;

    @Column(name = "held_balance", nullable = false)
    @ColumnDefault("0")
    private Long heldBalance = 0L;

    @Column(name = "lifetime_earned", nullable = false)
    @ColumnDefault("0")
    private Long lifetimeEarned = 0L;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    // Optimistic Locking
    @Version
    @Column(name = "rv", columnDefinition = "rowversion", insertable = false, updatable = false)
    private byte[] rv;
}