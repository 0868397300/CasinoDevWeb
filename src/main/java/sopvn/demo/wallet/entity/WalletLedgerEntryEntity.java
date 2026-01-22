package sopvn.demo.wallet.entity; // Đã đổi sang package wallet

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Table(name = "wallet_ledger_entries", schema = "wallet",
       uniqueConstraints = {
           @UniqueConstraint(name = "UX_wallet_ledger_idem", columnNames = "idempotency_key")
       })
@Data
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor
@AllArgsConstructor
public class WalletLedgerEntryEntity { // Tôi đổi tên cho khớp với bảng wallet_ledger_entries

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

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}