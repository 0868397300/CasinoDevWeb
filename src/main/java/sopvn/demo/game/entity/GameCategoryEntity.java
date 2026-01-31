package sopvn.demo.game.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.hibernate.annotations.ColumnDefault;

@Entity
@Table(name = "game_categories", schema = "game")
@Data
@EqualsAndHashCode(callSuper = true)
public class GameCategoryEntity {
	public GameCategoryEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public GameCategoryEntity(Long id, String code, String name, String iconUrl, String bannerUrl, Integer displayOrder,
			Boolean isActive) {
		super();
		this.id = id;
		this.code = code;
		this.name = name;
		this.iconUrl = iconUrl;
		this.bannerUrl = bannerUrl;
		this.displayOrder = displayOrder;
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

	public String getIconUrl() {
		return iconUrl;
	}

	public void setIconUrl(String iconUrl) {
		this.iconUrl = iconUrl;
	}

	public String getBannerUrl() {
		return bannerUrl;
	}

	public void setBannerUrl(String bannerUrl) {
		this.bannerUrl = bannerUrl;
	}

	public Integer getDisplayOrder() {
		return displayOrder;
	}

	public void setDisplayOrder(Integer displayOrder) {
		this.displayOrder = displayOrder;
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

    @Column(name = "icon_url", length = 500)
    private String iconUrl;

    @Column(name = "banner_url", length = 500)
    private String bannerUrl;

    @Column(name = "display_order")
    @ColumnDefault("0")
    private Integer displayOrder;

    @Column(name = "is_active")
    @ColumnDefault("1")
    private Boolean isActive;
}