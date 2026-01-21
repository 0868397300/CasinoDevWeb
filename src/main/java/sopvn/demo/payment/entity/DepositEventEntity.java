package sopvn.demo.payment.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Table(name = "deposit_events", schema = "payment")
@Data
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor
@AllArgsConstructor
public class DepositEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    // Liên kết với đơn nạp tiền (DepositOrder)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "deposit_order_id", nullable = false)
    private DepositOrderEntity depositOrder;

    @Column(name = "event_type", nullable = false, length = 30)
    private String eventType; // Ví dụ: IPN_RECEIVED, USER_RETURN

    // raw_payload lưu JSON hoặc Text trả về từ cổng thanh toán
    @Column(name = "raw_payload", nullable = false, columnDefinition = "nvarchar(max)")
    private String rawPayload;

    // Đánh dấu xem chữ ký số (Checksum) có hợp lệ không
    @Column(name = "signature_ok", nullable = false)
    @ColumnDefault("0")
    private Boolean signatureOk;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}