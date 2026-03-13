package sopvn.demo.core.entity;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Table(name = "user_credentials", schema = "core")
@Data
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor
@AllArgsConstructor
public class UserCredentialsEntity {

    public UserCredentialsEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public UserCredentialsEntity(Long userId, UserEntity user, String passwordHash, LocalDateTime passwordChangedAt) {
		super();
		this.userId = userId;
		this.user = user;
		this.passwordHash = passwordHash;
		this.passwordChangedAt = passwordChangedAt;
	}

	public Long getUserId() {
		return userId;
	}

	public void setUserId(Long userId) {
		this.userId = userId;
	}

	public UserEntity getUser() {
		return user;
	}

	public void setUser(UserEntity user) {
		this.user = user;
	}

	public String getPasswordHash() {
		return passwordHash;
	}

	public void setPasswordHash(String passwordHash) {
		this.passwordHash = passwordHash;
	}

	public LocalDateTime getPasswordChangedAt() {
		return passwordChangedAt;
	}

	public void setPasswordChangedAt(LocalDateTime passwordChangedAt) {
		this.passwordChangedAt = passwordChangedAt;
	}

	// PK cũng là FK trỏ tới users
    @Id
    @Column(name = "user_id")
    private Long userId;

    @OneToOne(fetch = FetchType.LAZY)
    @MapsId // Báo hiệu userId vừa là PK vừa là FK
    @JoinColumn(name = "user_id")
    private UserEntity user;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @LastModifiedDate
    @Column(name = "password_changed_at", nullable = false)
    private LocalDateTime passwordChangedAt;
}