package sopvn.demo.wallet.entity; // Đã đổi sang package wallet

import jakarta.persistence.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Table(name = "wallet_ledger_entries", schema = "wallet",
       uniqueConstraints = {
           @UniqueConstraint(name = "UX_wallet_ledger_idem", columnNames = "idempotency_key")
       })
@EntityListeners(AuditingEntityListener.class)

public class WalletLedgerEntryEntity { // Tôi đổi tên cho khớp với bảng wallet_ledger_entries

    public WalletLedgerEntryEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public WalletLedgerEntryEntity(Long id, WalletEntity wallet, String type, String direction, Long amount,
			String refType, Long refId, String idempotencyKey, LocalDateTime createdAt) {
		super();
		this.id = id;
		this.wallet = wallet;
		this.type = type;
		this.direction = direction;
		this.amount = amount;
		this.refType = refType;
		this.refId = refId;
		this.idempotencyKey = idempotencyKey;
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

	public String getType() {
		return type;
	}

	public void setType(String type) {
		this.type = type;
	}

	public String getDirection() {
		return direction;
	}

	public void setDirection(String direction) {
		this.direction = direction;
	}

	public Long getAmount() {
		return amount;
	}

	public void setAmount(Long amount) {
		this.amount = amount;
	}

	public String getRefType() {
		return refType;
	}

	public void setRefType(String refType) {
		this.refType = refType;
	}

	public Long getRefId() {
		return refId;
	}

	public void setRefId(Long refId) {
		this.refId = refId;
	}

	public String getIdempotencyKey() {
		return idempotencyKey;
	}

	public void setIdempotencyKey(String idempotencyKey) {
		this.idempotencyKey = idempotencyKey;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

    public Long getBalanceBefore() {
        return balanceBefore;
    }

    public void setBalanceBefore(Long balanceBefore) {
        this.balanceBefore = balanceBefore;
    }

    public Long getBalanceAfter() {
        return balanceAfter;
    }

    public void setBalanceAfter(Long balanceAfter) {
        this.balanceAfter = balanceAfter;
    }

    /**
     * Các service cập nhật WalletEntity trước khi ghi ledger, nên số dư hiện
     * tại trên entity chính là balance_after của giao dịch mới. Snapshot được
     * lưu ngay khi INSERT và không cần tính ngược lúc mở lịch sử.
     */
    @PrePersist
    void captureBalanceSnapshot() {
        if (balanceBefore != null && balanceAfter != null) {
            return;
        }
        if (wallet == null || wallet.getAvailableBalance() == null || amount == null) {
            throw new IllegalStateException("Cannot persist wallet ledger without a balance snapshot");
        }

        long after = wallet.getAvailableBalance();
        long before = after;
        if ("CREDIT".equalsIgnoreCase(direction)) {
            before = after - amount;
        } else if ("DEBIT".equalsIgnoreCase(direction)) {
            before = after + amount;
        }
        balanceBefore = before;
        balanceAfter = after;
    }

	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    // Quan hệ ManyToOne với WalletEntity (cùng package nên không cần import)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "wallet_id", nullable = false)
    private WalletEntity wallet;

    @Column(name = "type", nullable = false, length = 30)
    private String type; // Ví dụ: DEPOSIT, WITHDRAW, BET, WIN

    @Column(name = "direction", nullable = false, length = 10)
    private String direction; // CREDIT (Cộng), DEBIT (Trừ)

    @Column(name = "amount", nullable = false)
    private Long amount; // Số chip

    @Column(name = "ref_type", nullable = false, length = 30)
    private String refType; // Ví dụ: GAME_ROUND, DEPOSIT_ORDER

    @Column(name = "ref_id", nullable = false)
    private Long refId; // ID của ván game hoặc đơn nạp

    @Column(name = "idempotency_key", nullable = false, length = 120, unique = true)
    private String idempotencyKey; // Chống cộng/trừ tiền 2 lần (QUAN TRỌNG)

    @Column(name = "balance_before", nullable = false, updatable = false)
    private Long balanceBefore;

    @Column(name = "balance_after", nullable = false, updatable = false)
    private Long balanceAfter;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}