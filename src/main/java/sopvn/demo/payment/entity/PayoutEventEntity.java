package sopvn.demo.payment.entity;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Table(name = "payout_events", schema = "payment")
@Data
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor
@AllArgsConstructor
public class PayoutEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    // Liên kết với lệnh chi tiền (PayoutJob)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payout_job_id", nullable = false)
    private PayoutJobEntity payoutJob;

    @Column(name = "event_type", nullable = false, length = 30)
    private String eventType; // Ví dụ: PAYOUT_SUCCESS, PAYOUT_FAILED

    // Lưu JSON phản hồi từ cổng payout
    @Column(name = "raw_payload", nullable = false, columnDefinition = "nvarchar(max)")
    private String rawPayload;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}