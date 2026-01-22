package sopvn.demo.payment.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.ColumnDefault;

import java.time.LocalDateTime;

@Entity
@Table(name = "payout_jobs", schema = "payment")
@Data
public class PayoutJobEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    // Link tới yêu cầu rút tiền (Entity này đã tạo ở bước trước)
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "withdraw_request_id", nullable = false, unique = true)
    private WithdrawRequestEntity withdrawRequest;

    @Column(name = "provider",nullable = false, length = 20)
    @ColumnDefault("'MOCK'")
    private String provider;

    @Column(name = "status",nullable = false, length = 20)
    @ColumnDefault("'CREATED'")
    private String status; // CREATED, SENT, PAID, FAILED

    @Column(name = "requested_at")
    private LocalDateTime requestedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;
}