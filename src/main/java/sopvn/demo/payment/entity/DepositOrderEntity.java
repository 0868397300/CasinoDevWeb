package sopvn.demo.payment.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;
import sopvn.demo.core.entity.UserEntity;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "deposit_orders", schema = "payment")
@Data
public class DepositOrderEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "package_id")
    private DepositPackageEntity depositPackage;

    @Column(name = "order_code", nullable = false, unique = true, length = 60)
    private String orderCode;

    // Amount là tiền thật (VND) -> Decimal(18,2)
    @Column(name = "amount",nullable = false, precision = 18, scale = 2)
    private BigDecimal amount;

    @Column(name = "status",nullable = false, length = 20)
    @ColumnDefault("'PENDING'")
    private String status; // PENDING, SUCCESS

    @Column(name = "gateway",nullable = false, length = 30)
    @ColumnDefault("'VNPAY_SANDBOX'")
    private String gateway;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;
}