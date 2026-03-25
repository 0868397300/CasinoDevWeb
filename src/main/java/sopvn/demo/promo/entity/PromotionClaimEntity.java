package sopvn.demo.promo.entity;

import jakarta.persistence.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import sopvn.demo.core.entity.UserEntity;

import java.time.LocalDateTime;

@Entity
@Table(name = "promotion_claims", schema = "promo")
@EntityListeners(AuditingEntityListener.class)
public class PromotionClaimEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "promotion_id", nullable = false)
    private PromotionEntity promotion;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @CreatedDate
    @Column(name = "claim_at", nullable = false, updatable = false)
    private LocalDateTime claimAt;

    @Column(name = "granted_chip", nullable = false)
    private Long grantedChip;

    @Column(name = "ref_type", length = 30)
    private String refType;

    @Column(name = "ref_id")
    private Long refId;

    // FIX: Thêm các trường có trong DB nhưng thiếu trong entity
    @Column(name = "required_wager", nullable = false)
    private Long requiredWager = 0L;

    @Column(name = "current_wager", nullable = false)
    private Long currentWager = 0L;

    @Column(name = "wagering_status", nullable = false, length = 20)
    private String wageringStatus = "NOT_REQUIRED";

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public PromotionEntity getPromotion() {
        return promotion;
    }

    public void setPromotion(PromotionEntity promotion) {
        this.promotion = promotion;
    }

    public UserEntity getUser() {
        return user;
    }

    public void setUser(UserEntity user) {
        this.user = user;
    }

    public LocalDateTime getClaimAt() {
        return claimAt;
    }

    public void setClaimAt(LocalDateTime claimAt) {
        this.claimAt = claimAt;
    }

    public Long getGrantedChip() {
        return grantedChip;
    }

    public void setGrantedChip(Long grantedChip) {
        this.grantedChip = grantedChip;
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

    public Long getRequiredWager() {
        return requiredWager;
    }

    public void setRequiredWager(Long requiredWager) {
        this.requiredWager = requiredWager;
    }

    public Long getCurrentWager() {
        return currentWager;
    }

    public void setCurrentWager(Long currentWager) {
        this.currentWager = currentWager;
    }

    public String getWageringStatus() {
        return wageringStatus;
    }

    public void setWageringStatus(String wageringStatus) {
        this.wageringStatus = wageringStatus;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(LocalDateTime expiresAt) {
        this.expiresAt = expiresAt;
    }
}
