package sopvn.demo.payment.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;
import sopvn.demo.core.entity.UserEntity;
import java.time.LocalDateTime;

@Entity
@Table(name = "withdraw_requests", schema = "payment")
@Data
public class WithdrawRequestEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "channel_id", nullable = false)
    private WithdrawChannelEntity channel;

    @Column(name = "amount_chip", nullable = false)
    private Long amountChip; // Rút chip ảo

    @Column(name = "status",nullable = false, length = 30)
    @ColumnDefault("'PENDING_REVIEW'")
    private String status; 

    @Column(name = "note",length = 400)
    private String note;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "decided_at")
    private LocalDateTime decidedAt;
}