package sopvn.demo.promo.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.ColumnDefault;

@Entity
@Table(name = "missions", schema = "promo")
@Data
public class MissionEntity {

    public MissionEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public MissionEntity(Long id, String code, String name, String thumbnailUrl, String bannerUrl, String period,
			String targetJson, Long rewardChip, Boolean isActive) {
		super();
		this.id = id;
		this.code = code;
		this.name = name;
		this.thumbnailUrl = thumbnailUrl;
		this.bannerUrl = bannerUrl;
		this.period = period;
		this.targetJson = targetJson;
		this.rewardChip = rewardChip;
		this.isActive = isActive;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public String getCode() {
		return code;
	}

	public void setCode(String code) {
		this.code = code;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public String getThumbnailUrl() {
		return thumbnailUrl;
	}

	public void setThumbnailUrl(String thumbnailUrl) {
		this.thumbnailUrl = thumbnailUrl;
	}

	public String getBannerUrl() {
		return bannerUrl;
	}

	public void setBannerUrl(String bannerUrl) {
		this.bannerUrl = bannerUrl;
	}

	public String getPeriod() {
		return period;
	}

	public void setPeriod(String period) {
		this.period = period;
	}

	public String getTargetJson() {
		return targetJson;
	}

	public void setTargetJson(String targetJson) {
		this.targetJson = targetJson;
	}

	public Long getRewardChip() {
		return rewardChip;
	}

	public void setRewardChip(Long rewardChip) {
		this.rewardChip = rewardChip;
	}

	public Boolean getIsActive() {
		return isActive;
	}

	public void setIsActive(Boolean isActive) {
		this.isActive = isActive;
	}

	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "code",nullable = false, unique = true, length = 50)
    private String code;

    @Column(name = "name",nullable = false, length = 150)
    private String name;

    @Column(name = "thumbnail_url", length = 500)
    private String thumbnailUrl;

    @Column(name = "banner_url", length = 500)
    private String bannerUrl;

    @Column(name = "period",nullable = false, length = 10)
    private String period; // DAILY, WEEKLY

    @Column(name = "target_json", nullable = false, columnDefinition = "nvarchar(max)")
    private String targetJson;

    @Column(name = "reward_chip", nullable = false)
    private Long rewardChip;

    @Column(name = "is_active", nullable = false)
    @ColumnDefault("1")
    private Boolean isActive;
}