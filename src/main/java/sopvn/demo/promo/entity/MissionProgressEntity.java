package sopvn.demo.promo.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.ColumnDefault;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import sopvn.demo.core.entity.UserEntity;
import java.time.LocalDateTime;

@Entity
@Table(name = "mission_progress", schema = "promo")
@Data
@EntityListeners(AuditingEntityListener.class)
public class MissionProgressEntity {

    public MissionProgressEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public MissionProgressEntity(Long id, MissionEntity mission, UserEntity user, String progressJson, String status,
			LocalDateTime updatedAt) {
		super();
		this.id = id;
		this.mission = mission;
		this.user = user;
		this.progressJson = progressJson;
		this.status = status;
		this.updatedAt = updatedAt;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public MissionEntity getMission() {
		return mission;
	}

	public void setMission(MissionEntity mission) {
		this.mission = mission;
	}

	public UserEntity getUser() {
		return user;
	}

	public void setUser(UserEntity user) {
		this.user = user;
	}

	public String getProgressJson() {
		return progressJson;
	}

	public void setProgressJson(String progressJson) {
		this.progressJson = progressJson;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public LocalDateTime getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(LocalDateTime updatedAt) {
		this.updatedAt = updatedAt;
	}

	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "mission_id", nullable = false)
    private MissionEntity mission;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private UserEntity user;

    @Column(name = "progress_json", nullable = false, columnDefinition = "nvarchar(max)")
    private String progressJson;

    @Column(name = "status",nullable = false, length = 15)
    @ColumnDefault("'IN_PROGRESS'")
    private String status;


    @Column(name = "period_key", length = 32)
    private String periodKey;

    @Column(name = "reward_amount")
    private Long rewardAmount;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "claimed_at")
    private LocalDateTime claimedAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}