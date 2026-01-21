package sopvn.demo.wallet.entity;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "balance_snapshots", schema = "wallet",
       uniqueConstraints = {
           @UniqueConstraint(name = "UX_balance_snapshots_day", columnNames = {"wallet_id", "as_of_date"})
       })
@Data
@EntityListeners(AuditingEntityListener.class)
public class BalanceSnapshotEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "wallet_id", nullable = false)
    private WalletEntity wallet;

    @Column(name = "as_of_date", nullable = false)
    private LocalDate asOfDate;

    @Column(name = "available_balance", nullable = false)
    private Long availableBalance;

    @Column(name = "held_balance", nullable = false)
    private Long heldBalance;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}