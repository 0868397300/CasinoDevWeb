package sopvn.demo.admin.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import sopvn.demo.core.entity.UserEntity; // Import User từ Core

import java.time.LocalDateTime;

@Entity
@Table(name = "audit_logs", schema = "admin")
@Data
@EntityListeners(AuditingEntityListener.class)
public class AuditLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_user_id", nullable = false)
    private UserEntity actor; // Người thực hiện hành động (Admin/System)

    public AuditLogEntity(Long id, UserEntity actor, String actorRole, String action, String targetType, Long targetId,
			String metaJson, LocalDateTime createdAt) {
		super();
		this.id = id;
		this.actor = actor;
		this.actorRole = actorRole;
		this.action = action;
		this.targetType = targetType;
		this.targetId = targetId;
		this.metaJson = metaJson;
		this.createdAt = createdAt;
	}

	public AuditLogEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public UserEntity getActor() {
		return actor;
	}

	public void setActor(UserEntity actor) {
		this.actor = actor;
	}

	public String getActorRole() {
		return actorRole;
	}

	public void setActorRole(String actorRole) {
		this.actorRole = actorRole;
	}

	public String getAction() {
		return action;
	}

	public void setAction(String action) {
		this.action = action;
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

	public String getMetaJson() {
		return metaJson;
	}

	public void setMetaJson(String metaJson) {
		this.metaJson = metaJson;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	@Column(name = "actor_role", nullable = false, length = 50)
    private String actorRole;

    @Column(name = "action",nullable = false, length = 80)
    private String action; // CREATE_USER, APPROVE_WITHDRAW...

    @Column(name = "target_type", nullable = false, length = 50)
    private String targetType; // USER, TRANSACTION, GAME...

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    @Column(name = "meta_json", columnDefinition = "nvarchar(max)")
    private String metaJson; // Lưu chi tiết thay đổi dạng JSON

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}