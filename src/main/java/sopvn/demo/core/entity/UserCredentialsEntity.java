package sopvn.demo.core.entity;

import jakarta.persistence.*;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Table(name = "user_credentials", schema = "core")
@EntityListeners(AuditingEntityListener.class)
public class UserCredentialsEntity {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @OneToOne(fetch = FetchType.LAZY)
    @MapsId
    @JoinColumn(name = "user_id")
    private UserEntity user;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @LastModifiedDate
    @Column(name = "password_changed_at", nullable = false)
    private LocalDateTime passwordChangedAt;

    @Column(name = "withdraw_password_hash", length = 255)
    private String withdrawPasswordHash;

    @Column(name = "withdraw_password_changed_at")
    private LocalDateTime withdrawPasswordChangedAt;

    @Column(name = "withdraw_failed_attempts", nullable = false)
    private Integer withdrawFailedAttempts = 0;

    @Column(name = "withdraw_locked_until")
    private LocalDateTime withdrawLockedUntil;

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

    public String getWithdrawPasswordHash() {
        return withdrawPasswordHash;
    }

    public void setWithdrawPasswordHash(String withdrawPasswordHash) {
        this.withdrawPasswordHash = withdrawPasswordHash;
    }

    public LocalDateTime getWithdrawPasswordChangedAt() {
        return withdrawPasswordChangedAt;
    }

    public void setWithdrawPasswordChangedAt(LocalDateTime withdrawPasswordChangedAt) {
        this.withdrawPasswordChangedAt = withdrawPasswordChangedAt;
    }

    public Integer getWithdrawFailedAttempts() {
        return withdrawFailedAttempts;
    }

    public void setWithdrawFailedAttempts(Integer withdrawFailedAttempts) {
        this.withdrawFailedAttempts = withdrawFailedAttempts;
    }

    public LocalDateTime getWithdrawLockedUntil() {
        return withdrawLockedUntil;
    }

    public void setWithdrawLockedUntil(LocalDateTime withdrawLockedUntil) {
        this.withdrawLockedUntil = withdrawLockedUntil;
    }
}
