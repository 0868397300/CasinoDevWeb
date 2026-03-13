package sopvn.demo.admin.entity;

import jakarta.persistence.*;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import sopvn.demo.core.entity.UserEntity;
import java.time.LocalDateTime;

@Entity
@Table(name = "admin_actions", schema = "admin")
@EntityListeners(AuditingEntityListener.class)
public class AdminActionEntity {

    public AdminActionEntity() {
		super();
		// TODO Auto-generated constructor stub
	}
    
    public AdminActionEntity(Long id, UserEntity adminUser, String actionType, String targetType, Long targetId,
			String reason, LocalDateTime createdAt) {
		super();
		this.id = id;
		this.adminUser = adminUser;
		this.actionType = actionType;
		this.targetType = targetType;
		this.targetId = targetId;
		this.reason = reason;
		this.createdAt = createdAt;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public UserEntity getAdminUser() {
		return adminUser;
	}

	public void setAdminUser(UserEntity adminUser) {
		this.adminUser = adminUser;
	}

	public String getActionType() {
		return actionType;
	}

	public void setActionType(String actionType) {
		this.actionType = actionType;
	}

	public String getTargetType() {
		return targetType;
	}

	public void setTargetType(String targetType) {
		this.targetType = targetType;
	}

	public Long getTargetId() {
		return targetId;
	}

	public void setTargetId(Long targetId) {
		this.targetId = targetId;
	}

	public String getReason() {
		return reason;
	}

	public void setReason(String reason) {
		this.reason = reason;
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

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "admin_user_id", nullable = false)
    private UserEntity adminUser;

    @Column(name = "action_type", nullable = false, length = 80)
    private String actionType; // LOCK_USER, REFUND_BET

    @Column(name = "target_type", nullable = false, length = 50)
    private String targetType;

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    @Column(name = "reason",nullable = false, length = 400)
    private String reason;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}