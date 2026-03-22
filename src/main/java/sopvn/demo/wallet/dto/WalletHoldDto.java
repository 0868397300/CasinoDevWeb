package sopvn.demo.wallet.dto;

import java.time.LocalDateTime;

public class WalletHoldDto {
    private Long id;
    private String holdType;    // WITHDRAW, DISPUTE
    private Long amount;
    private String status;      // HELD, RELEASED
    
    // [MỚI] Thêm trường này để fix lỗi crash
    private String refType;     // WITHDRAW_REQUEST, ROUND...
    
    private Long refId;         // ID phiếu rút tiền
    private LocalDateTime createdAt;
    private LocalDateTime releasedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getHoldType() { return holdType; }
    public void setHoldType(String holdType) { this.holdType = holdType; }

    public Long getAmount() { return amount; }
    public void setAmount(Long amount) { this.amount = amount; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    // [MỚI] Getter & Setter cho refType
    public String getRefType() { return refType; }
    public void setRefType(String refType) { this.refType = refType; }

    public Long getRefId() { return refId; }
    public void setRefId(Long refId) { this.refId = refId; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getReleasedAt() { return releasedAt; }
    public void setReleasedAt(LocalDateTime releasedAt) { this.releasedAt = releasedAt; }

    public WalletHoldDto(Long id, String holdType, Long amount, String status, String refType, Long refId, LocalDateTime createdAt, LocalDateTime releasedAt) {
        this.id = id;
        this.holdType = holdType;
        this.amount = amount;
        this.status = status;
        this.refType = refType;
        this.refId = refId;
        this.createdAt = createdAt;
        this.releasedAt = releasedAt;
    }

    public WalletHoldDto() {
    }
}