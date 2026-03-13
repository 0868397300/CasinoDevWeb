package sopvn.demo.risk.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.ColumnDefault;
import sopvn.demo.core.entity.UserEntity;
import java.time.LocalDateTime;

@Entity
@Table(name = "risk_cases", schema = "risk")
@Data
public class RiskCaseEntity {

    public RiskCaseEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public RiskCaseEntity(Long id, RiskEventEntity riskEvent, UserEntity assignedAdmin, String status,
			String resolution, LocalDateTime closedAt) {
		super();
		this.id = id;
		this.riskEvent = riskEvent;
		this.assignedAdmin = assignedAdmin;
		this.status = status;
		this.resolution = resolution;
		this.closedAt = closedAt;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public RiskEventEntity getRiskEvent() {
		return riskEvent;
	}

	public void setRiskEvent(RiskEventEntity riskEvent) {
		this.riskEvent = riskEvent;
	}

	public UserEntity getAssignedAdmin() {
		return assignedAdmin;
	}

	public void setAssignedAdmin(UserEntity assignedAdmin) {
		this.assignedAdmin = assignedAdmin;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public String getResolution() {
		return resolution;
	}

	public void setResolution(String resolution) {
		this.resolution = resolution;
	}

	public LocalDateTime getClosedAt() {
		return closedAt;
	}

	public void setClosedAt(LocalDateTime closedAt) {
		this.closedAt = closedAt;
	}

	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "risk_event_id", nullable = false, unique = true)
    private RiskEventEntity riskEvent;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_admin_id")
    private UserEntity assignedAdmin;

    @Column(name = "status",nullable = false, length = 15)
    @ColumnDefault("'OPEN'")
    private String status;

    @Column(name = "resolution",length = 500)
    private String resolution;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;
}