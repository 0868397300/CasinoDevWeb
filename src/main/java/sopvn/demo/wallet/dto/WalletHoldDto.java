package sopvn.demo.wallet.dto;

import java.time.LocalDateTime;

/**
 * Dữ liệu hiển thị một khoản tiền đang/đã bị giữ.
 * Các trường reason/reference được suy ra từ hold_type, ref_type và bản ghi nghiệp vụ liên quan,
 * vì schema wallet.wallet_holds hiện tại không cần thêm cột mô tả.
 */
public class WalletHoldDto {
    private Long id;
    private Long walletId;
    private Long userId;
    private String username;
    private String email;
    private String holdType;
    private String holdTypeLabel;
    private Long amount;
    private String status;
    private String statusLabel;
    private String refType;
    private Long refId;
    private String referenceLabel;
    private String referenceUrl;
    private String reasonTitle;
    private String reasonDetail;
    private LocalDateTime createdAt;
    private LocalDateTime releasedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getWalletId() { return walletId; }
    public void setWalletId(Long walletId) { this.walletId = walletId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getHoldType() { return holdType; }
    public void setHoldType(String holdType) { this.holdType = holdType; }
    public String getHoldTypeLabel() { return holdTypeLabel; }
    public void setHoldTypeLabel(String holdTypeLabel) { this.holdTypeLabel = holdTypeLabel; }
    public Long getAmount() { return amount; }
    public void setAmount(Long amount) { this.amount = amount; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getStatusLabel() { return statusLabel; }
    public void setStatusLabel(String statusLabel) { this.statusLabel = statusLabel; }
    public String getRefType() { return refType; }
    public void setRefType(String refType) { this.refType = refType; }
    public Long getRefId() { return refId; }
    public void setRefId(Long refId) { this.refId = refId; }
    public String getReferenceLabel() { return referenceLabel; }
    public void setReferenceLabel(String referenceLabel) { this.referenceLabel = referenceLabel; }
    public String getReferenceUrl() { return referenceUrl; }
    public void setReferenceUrl(String referenceUrl) { this.referenceUrl = referenceUrl; }
    public String getReasonTitle() { return reasonTitle; }
    public void setReasonTitle(String reasonTitle) { this.reasonTitle = reasonTitle; }
    public String getReasonDetail() { return reasonDetail; }
    public void setReasonDetail(String reasonDetail) { this.reasonDetail = reasonDetail; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getReleasedAt() { return releasedAt; }
    public void setReleasedAt(LocalDateTime releasedAt) { this.releasedAt = releasedAt; }

    public WalletHoldDto() {}
}
