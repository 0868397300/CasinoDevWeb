package sopvn.demo.game.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.hibernate.annotations.ColumnDefault;

import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity
@Table(name = "game_providers", schema = "game")
@Data
@EqualsAndHashCode(callSuper = true)
public class GameProviderEntity {
	
	public GameProviderEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public GameProviderEntity(Long id, String code, String name, String website, String logoUrl, String bannerUrl,
			Boolean isActive, GameCategoryEntity category) {
		super();
		this.id = id;
		this.code = code;
		this.name = name;
		this.website = website;
		this.logoUrl = logoUrl;
		this.bannerUrl = bannerUrl;
		this.isActive = isActive;
		this.category = category;
	}

	public GameCategoryEntity getCategory() {
		return category;
	}

	public void setCategory(GameCategoryEntity category) {
		this.category = category;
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

	public String getWebsite() {
		return website;
	}

	public void setWebsite(String website) {
		this.website = website;
	}

	public String getLogoUrl() {
		return logoUrl;
	}

	public void setLogoUrl(String logoUrl) {
		this.logoUrl = logoUrl;
	}

	public String getBannerUrl() {
		return bannerUrl;
	}

	public void setBannerUrl(String bannerUrl) {
		this.bannerUrl = bannerUrl;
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

    @Column(name = "name",nullable = false, length = 100)
    private String name;

    @Column(name = "website",length = 255)
    private String website;

    @Column(name = "logo_url", length = 500)
    private String logoUrl;
    
    @Column(name = "banner_url", length = 500)
    private String bannerUrl;

    @Column(name = "is_active")
    @ColumnDefault("1")
    private Boolean isActive;
    
    // Mapping các khóa ngoại (Foreign Keys)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id", nullable = false)
    @JsonIgnore
    private GameCategoryEntity category;
}