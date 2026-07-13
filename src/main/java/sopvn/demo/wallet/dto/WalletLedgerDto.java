package sopvn.demo.wallet.dto;

import java.time.LocalDateTime;

/** Dòng biến động ví đã được làm giàu thông tin để admin đọc được nguyên nhân nghiệp vụ. */
public class WalletLedgerDto {
    private Long id;
    private String type;
    private String typeLabel;
    private String direction;
    private String directionLabel;
    private Long amount;
    private String balanceBucket;
    private String description;
    private String refType;
    private Long refId;
    private String referenceLabel;
    private String referenceDetail;
    private String referenceUrl;
    private LocalDateTime createdAt;
    private Long userId;
    private String username;
    private String email;
    private String idempotencyKey;

    public WalletLedgerDto() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getTypeLabel() { return typeLabel; }
    public void setTypeLabel(String typeLabel) { this.typeLabel = typeLabel; }
    public String getDirection() { return direction; }
    public void setDirection(String direction) { this.direction = direction; }
    public String getDirectionLabel() { return directionLabel; }
    public void setDirectionLabel(String directionLabel) { this.directionLabel = directionLabel; }
    public Long getAmount() { return amount; }
    public void setAmount(Long amount) { this.amount = amount; }
    public String getBalanceBucket() { return balanceBucket; }
    public void setBalanceBucket(String balanceBucket) { this.balanceBucket = balanceBucket; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getRefType() { return refType; }
    public void setRefType(String refType) { this.refType = refType; }
    public Long getRefId() { return refId; }
    public void setRefId(Long refId) { this.refId = refId; }
    public String getReferenceLabel() { return referenceLabel; }
    public void setReferenceLabel(String referenceLabel) { this.referenceLabel = referenceLabel; }
    public String getReferenceDetail() { return referenceDetail; }
    public void setReferenceDetail(String referenceDetail) { this.referenceDetail = referenceDetail; }
    public String getReferenceUrl() { return referenceUrl; }
    public void setReferenceUrl(String referenceUrl) { this.referenceUrl = referenceUrl; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
}
