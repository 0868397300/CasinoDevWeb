package sopvn.demo.core.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "otp_requests", schema = "core")
@Data
@EntityListeners(AuditingEntityListener.class)
public class OtpRequestEntity {

    public UUID getId() {
		return id;
	}

	public void setId(UUID id) {
		this.id = id;
	}

	public UserEntity getUser() {
		return user;
	}

	public void setUser(UserEntity user) {
		this.user = user;
	}

	public String getChannel() {
		return channel;
	}

	public void setChannel(String channel) {
		this.channel = channel;
	}

	public String getOtpHash() {
		return otpHash;
	}

	public void setOtpHash(String otpHash) {
		this.otpHash = otpHash;
	}

	public LocalDateTime getExpiresAt() {
		return expiresAt;
	}

	public void setExpiresAt(LocalDateTime expiresAt) {
		this.expiresAt = expiresAt;
	}

	public LocalDateTime getConsumedAt() {
		return consumedAt;
	}

	public void setConsumedAt(LocalDateTime consumedAt) {
		this.consumedAt = consumedAt;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	public String getPurpose() { return purpose; }

	public void setPurpose(String purpose) { this.purpose = purpose; }

	public Integer getAttemptCount() { return attemptCount; }

	public void setAttemptCount(Integer attemptCount) { this.attemptCount = attemptCount; }

	public OtpRequestEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public OtpRequestEntity(UUID id, UserEntity user, String channel, String otpHash, LocalDateTime expiresAt,
			LocalDateTime consumedAt, LocalDateTime createdAt) {
		super();
		this.id = id;
		this.user = user;
		this.channel = channel;
		this.otpHash = otpHash;
		this.expiresAt = expiresAt;
		this.consumedAt = consumedAt;
		this.createdAt = createdAt;
	}

	@Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(name = "id")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private UserEntity user;

    @Column(name = "channel",nullable = false, length = 10)
    private String channel; // EMAIL, SMS

    @Column(name = "otp_hash", nullable = false, length = 200)
    private String otpHash;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "consumed_at")
    private LocalDateTime consumedAt;

    @Column(name = "purpose", nullable = false, length = 30)
    private String purpose;

    @Column(name = "attempt_count", nullable = false)
    private Integer attemptCount = 0;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
    

    
    
    
}