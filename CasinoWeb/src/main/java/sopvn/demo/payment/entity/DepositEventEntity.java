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

    public DepositEventEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public DepositEventEntity(Long id, DepositOrderEntity depositOrder, String eventType, String rawPayload,
			Boolean signatureOk, LocalDateTime createdAt) {
		super();
		this.id = id;
		this.depositOrder = depositOrder;
		this.eventType = eventType;
		this.rawPayload = rawPayload;
		this.signatureOk = signatureOk;
		this.createdAt = createdAt;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public DepositOrderEntity getDepositOrder() {
		return depositOrder;
	}

	public void setDepositOrder(DepositOrderEntity depositOrder) {
		this.depositOrder = depositOrder;
	}

	public String getEventType() {
		return eventType;
	}

	public void setEventType(String eventType) {
		this.eventType = eventType;
	}

	public String getRawPayload() {
		return rawPayload;
	}

	public void setRawPayload(String rawPayload) {
		this.rawPayload = rawPayload;
	}

	public Boolean getSignatureOk() {
		return signatureOk;
	}

	public void setSignatureOk(Boolean signatureOk) {
		this.signatureOk = signatureOk;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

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