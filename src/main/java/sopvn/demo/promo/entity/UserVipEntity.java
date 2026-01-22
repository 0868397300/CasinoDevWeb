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