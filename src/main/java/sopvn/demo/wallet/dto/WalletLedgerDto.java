package sopvn.demo.wallet.dto;

import java.time.LocalDateTime;

public class WalletLedgerDto {
    private Long id;
    private String type;        // BET, WIN, DEPOSIT...
    private String direction;   // CREDIT (Cộng), DEBIT (Trừ)
    private Long amount;
    private String refType;     // ROUND, DEPOSIT_ORDER...
    private Long refId;         // ID của ván chơi hoặc đơn nạp
    private LocalDateTime createdAt;
	public Long getId() {
		return id;
	}
	public void setId(Long id) {
		this.id = id;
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
	public LocalDateTime getCreatedAt() {
		return createdAt;
	}
	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}
	public WalletLedgerDto(Long id, String type, String direction, Long amount, String refType, Long refId,
			LocalDateTime createdAt) {
		super();
		this.id = id;
		this.type = type;
		this.direction = direction;
		this.amount = amount;
		this.refType = refType;
		this.refId = refId;
		this.createdAt = createdAt;
	}
	public WalletLedgerDto() {
		super();
		// TODO Auto-generated constructor stub
	}

    
}