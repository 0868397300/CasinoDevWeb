package sopvn.demo.payment.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.ColumnDefault;

import java.time.LocalDateTime;

@Entity
@Table(name = "payout_jobs", schema = "payment")
@Data
public class PayoutJobEntity {

    public PayoutJobEntity(Long id, WithdrawRequestEntity withdrawRequest, String provider, String status,
			LocalDateTime requestedAt, LocalDateTime completedAt) {
		super();
		this.id = id;
		this.withdrawRequest = withdrawRequest;
		this.provider = provider;
		this.status = status;
		this.requestedAt = requestedAt;
		this.completedAt = completedAt;
	}

	public PayoutJobEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public WithdrawRequestEntity getWithdrawRequest() {
		return withdrawRequest;
	}

	public void setWithdrawRequest(WithdrawRequestEntity withdrawRequest) {
		this.withdrawRequest = withdrawRequest;
	}

	public String getProvider() {
		return provider;
	}

	public void setProvider(String provider) {
		this.provider = provider;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public LocalDateTime getRequestedAt() {
		return requestedAt;
	}

	public void setRequestedAt(LocalDateTime requestedAt) {
		this.requestedAt = requestedAt;
	}

	public LocalDateTime getCompletedAt() {
		return completedAt;
	}

	public void setCompletedAt(LocalDateTime completedAt) {
		this.completedAt = completedAt;
	}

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