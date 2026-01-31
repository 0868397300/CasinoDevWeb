package sopvn.demo.promo.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.ColumnDefault;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import sopvn.demo.core.entity.UserEntity;

import java.time.LocalDateTime;

@Entity
@Table(name = "user_vip", schema = "promo")
@Data
@EntityListeners(AuditingEntityListener.class)
public class UserVipEntity {

    public UserVipEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public UserVipEntity(Long userId, UserEntity user, VipTierEntity vipTier, Long vipPoints, LocalDateTime updatedAt) {
		super();
		this.userId = userId;
		this.user = user;
		this.vipTier = vipTier;
		this.vipPoints = vipPoints;
		this.updatedAt = updatedAt;
	}

	public Long getUserId() {
		return userId;
	}

	public void setUserId(Long userId) {
		this.userId = userId;
	}

	public UserEntity getUser() {
		return user;
	}

	public void setUser(UserEntity user) {
		this.user = user;
	}

	public VipTierEntity getVipTier() {
		return vipTier;
	}

	public void setVipTier(VipTierEntity vipTier) {
		this.vipTier = vipTier;
	}

	public Long getVipPoints() {
		return vipPoints;
	}

	public void setVipPoints(Long vipPoints) {
		this.vipPoints = vipPoints;
	}

	public LocalDateTime getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(LocalDateTime updatedAt) {
		this.updatedAt = updatedAt;
	}

	@Id
    @Column(name = "user_id")
    private Long userId;

    @OneToOne(fetch = FetchType.LAZY)
    @MapsId // Khóa chính cũng là khóa ngoại trỏ về Users
    @JoinColumn(name = "user_id")
    private UserEntity user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vip_tier_id", nullable = false)
    private VipTierEntity vipTier;

    @Column(name = "vip_points", nullable = false)
    @ColumnDefault("0")
    private Long vipPoints;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}