package sopvn.demo.core.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "user_devices", schema = "core")
@Data
@EntityListeners(AuditingEntityListener.class)
public class UserDeviceEntity {

    public UserDeviceEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public UserDeviceEntity(UUID id, UserEntity user, String deviceFingerprint, String platform,
			LocalDateTime lastSeenAt, LocalDateTime createdAt) {
		super();
		this.id = id;
		this.user = user;
		this.deviceFingerprint = deviceFingerprint;
		this.platform = platform;
		this.lastSeenAt = lastSeenAt;
		this.createdAt = createdAt;
	}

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

	public String getDeviceFingerprint() {
		return deviceFingerprint;
	}

	public void setDeviceFingerprint(String deviceFingerprint) {
		this.deviceFingerprint = deviceFingerprint;
	}

	public String getPlatform() {
		return platform;
	}

	public void setPlatform(String platform) {
		this.platform = platform;
	}

	public LocalDateTime getLastSeenAt() {
		return lastSeenAt;
	}

	public void setLastSeenAt(LocalDateTime lastSeenAt) {
		this.lastSeenAt = lastSeenAt;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	@Id
    @GeneratedValue(strategy = GenerationType.AUTO) // SQL Server: default NEWSEQUENTIALID()
    @Column(name = "id")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @Column(name = "device_fingerprint", nullable = false, length = 128)
    private String deviceFingerprint;

    @Column(name = "platform",nullable = false, length = 20)
    private String platform; // WEB, ANDROID, IOS

    @LastModifiedDate // Map với last_seen_at
    @Column(name = "last_seen_at", nullable = false)
    private LocalDateTime lastSeenAt;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
    
    @Column(name = "status", nullable = false, length = 20)
    private String status = "ACTIVE"; // ACTIVE, BLOCKED

    @Column(name = "blocked_at")
    private LocalDateTime blockedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "blocked_by")
    private UserEntity blockedBy;

    @Column(name = "blocked_reason", length = 255)
    private String blockedReason;
    
    @PrePersist
    private void applyInsertDefaults() {
        if (status == null || status.isBlank()) {
            status = "ACTIVE";
        }
        if (platform == null || platform.isBlank()) {
            platform = "WEB";
        }
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) {
            createdAt = now;
        }
        if (lastSeenAt == null) {
            lastSeenAt = now;
        }
    }

    @PreUpdate
    private void applyUpdateDefaults() {
        if (status == null || status.isBlank()) {
            status = "ACTIVE";
        }
        if (lastSeenAt == null) {
            lastSeenAt = LocalDateTime.now();
        }
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDateTime getBlockedAt() {
        return blockedAt;
    }

    public void setBlockedAt(LocalDateTime blockedAt) {
        this.blockedAt = blockedAt;
    }

    public UserEntity getBlockedBy() {
        return blockedBy;
    }

    public void setBlockedBy(UserEntity blockedBy) {
        this.blockedBy = blockedBy;
    }

    public String getBlockedReason() {
        return blockedReason;
    }

    public void setBlockedReason(String blockedReason) {
        this.blockedReason = blockedReason;
    }
    
    
    
    
}