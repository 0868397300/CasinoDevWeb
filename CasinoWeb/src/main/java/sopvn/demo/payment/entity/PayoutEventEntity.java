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

    public PayoutEventEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public PayoutEventEntity(Long id, PayoutJobEntity payoutJob, String eventType, String rawPayload,
			LocalDateTime createdAt) {
		super();
		this.id = id;
		this.payoutJob = payoutJob;
		this.eventType = eventType;
		this.rawPayload = rawPayload;
		this.createdAt = createdAt;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public PayoutJobEntity getPayoutJob() {
		return payoutJob;
	}

	public void setPayoutJob(PayoutJobEntity payoutJob) {
		this.payoutJob = payoutJob;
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