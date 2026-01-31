package sopvn.demo.support.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import sopvn.demo.core.entity.UserEntity;
import java.time.LocalDateTime;

@Entity
@Table(name = "device_tokens", schema = "support")
@Data
@EntityListeners(AuditingEntityListener.class)
public class DeviceTokenEntity {

    public DeviceTokenEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public DeviceTokenEntity(Long id, UserEntity user, String platform, String token, LocalDateTime createdAt,
			LocalDateTime revokedAt) {
		super();
		this.id = id;
		this.user = user;
		this.platform = platform;
		this.token = token;
		this.createdAt = createdAt;
		this.revokedAt = revokedAt;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public UserEntity getUser() {
		return user;
	}

	public void setUser(UserEntity user) {
		this.user = user;
	}

	public String getPlatform() {
		return platform;
	}

	public void setPlatform(String platform) {
		this.platform = platform;
	}

	public String getToken() {
		return token;
	}

	public void setToken(String token) {
		this.token = token;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	public LocalDateTime getRevokedAt() {
		return revokedAt;
	}

	public void setRevokedAt(LocalDateTime revokedAt) {
		this.revokedAt = revokedAt;
	}

	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @Column(name = "platform",nullable = false, length = 10)
    private String platform; // ANDROID, IOS

    @Column(name = "token",nullable = false, length = 300, unique = true)
    private String token;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "revoked_at")
    private LocalDateTime revokedAt;
}