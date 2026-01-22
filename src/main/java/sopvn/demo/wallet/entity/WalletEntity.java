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
    @Column(name = "rv", insertable = false, updatable = false)
    private byte[] rv;
}