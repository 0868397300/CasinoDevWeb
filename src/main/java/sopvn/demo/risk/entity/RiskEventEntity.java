package sopvn.demo.risk.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.ColumnDefault;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import sopvn.demo.core.entity.UserEntity;
import java.time.LocalDateTime;

@Entity
@Table(name = "risk_events", schema = "risk")
@Data
@EntityListeners(AuditingEntityListener.class)
public class RiskEventEntity {

    public RiskEventEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public RiskEventEntity(Long id, UserEntity user, RiskRuleEntity rule, String severity, String status,
			String metaJson, LocalDateTime createdAt) {
		super();
		this.id = id;
		this.user = user;
		this.rule = rule;
		this.severity = severity;
		this.status = status;
		this.metaJson = metaJson;
		this.createdAt = createdAt;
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

	public RiskRuleEntity getRule() {
		return rule;
	}

	public void setRule(RiskRuleEntity rule) {
		this.rule = rule;
	}

	public String getSeverity() {
		return severity;
	}

	public void setSeverity(String severity) {
		this.severity = severity;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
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

	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rule_id", nullable = false)
    private RiskRuleEntity rule; 

    @Column(name = "severity",nullable = false, length = 10)
    private String severity; // LOW, MED, HIGH

    @Column(name = "status",nullable = false, length = 10)
    @ColumnDefault("'OPEN'")
    private String status; // OPEN, RESOLVED

    @Column(name = "meta_json", columnDefinition = "nvarchar(max)")
    private String metaJson;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}