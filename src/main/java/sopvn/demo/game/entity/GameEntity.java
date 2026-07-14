package sopvn.demo.game.entity;

import jakarta.persistence.*;
import lombok.*;
import sopvn.demo.core.entity.UserEntity;

import java.time.LocalDateTime;
import java.util.Set;

import org.hibernate.annotations.ColumnDefault;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;

@Entity
@Table(name = "games", schema = "game")
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@AllArgsConstructor
public class GameEntity {
	
	public GameEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public GameEntity(Long id, String code, String name, GameCategoryEntity category, GameProviderEntity provider,
			GameTypeEntity gameType, String thumbnailUrl, String bannerUrl, String status, Long minBet, Long maxBet,
			Boolean hasDemo, LocalDateTime createdAt, LocalDateTime updatedAt, Set<GameTagEntity> tags,
			Set<UserEntity> favoritedByUsers) {
		super();
		this.id = id;
		this.code = code;
		this.name = name;
		this.category = category;
		this.provider = provider;
		this.gameType = gameType;
		this.thumbnailUrl = thumbnailUrl;
		this.bannerUrl = bannerUrl;
		this.status = status;
		this.minBet = minBet;
		this.maxBet = maxBet;
		this.hasDemo = hasDemo;
		this.createdAt = createdAt;
		this.updatedAt = updatedAt;
		this.tags = tags;
		this.favoritedByUsers = favoritedByUsers;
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

	public GameCategoryEntity getCategory() {
		return category;
	}

	public void setCategory(GameCategoryEntity category) {
		this.category = category;
	}

	public GameProviderEntity getProvider() {
		return provider;
	}

	public void setProvider(GameProviderEntity provider) {
		this.provider = provider;
	}

	public GameTypeEntity getGameType() {
		return gameType;
	}

	public void setGameType(GameTypeEntity gameType) {
		this.gameType = gameType;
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

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public Long getMinBet() {
		return minBet;
	}

	public void setMinBet(Long minBet) {
		this.minBet = minBet;
	}

	public Long getMaxBet() {
		return maxBet;
	}

	public void setMaxBet(Long maxBet) {
		this.maxBet = maxBet;
	}

	public Boolean getHasDemo() {
		return hasDemo;
	}

	public void setHasDemo(Boolean hasDemo) {
		this.hasDemo = hasDemo;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	public LocalDateTime getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(LocalDateTime updatedAt) {
		this.updatedAt = updatedAt;
	}

	public java.util.Set<GameTagEntity> getTags() {
		return tags;
	}

	public void setTags(java.util.Set<GameTagEntity> tags) {
		this.tags = tags;
	}

	public java.util.Set<sopvn.demo.core.entity.UserEntity> getFavoritedByUsers() {
		return favoritedByUsers;
	}

	public void setFavoritedByUsers(java.util.Set<sopvn.demo.core.entity.UserEntity> favoritedByUsers) {
		this.favoritedByUsers = favoritedByUsers;
	}

	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id")
    private Long id;

    @Column(name = "code",nullable = false, unique = true, length = 80)
    private String code;

    @Column(name = "name",nullable = false, length = 150)
    private String name;

    // Mapping các khóa ngoại (Foreign Keys)
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "category_id", nullable = false)
    private GameCategoryEntity category;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "provider_id", nullable = false) 
    private GameProviderEntity provider; 

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "game_type_id", nullable = false)
    private GameTypeEntity gameType;

    @Column(name = "thumbnail_url", length = 500)
    private String thumbnailUrl;

    @Column(name = "banner_url", length = 500)
    private String bannerUrl;

    @Column(name = "status",nullable = false, length = 20)
    @ColumnDefault("'ACTIVE'")
    private String status;

    @Column(name = "min_bet", nullable = false)
    @ColumnDefault("10")
    private Long minBet;

    @Column(name = "max_bet", nullable = false)
    @ColumnDefault("10000")
    private Long maxBet;

    @Column(name = "has_demo", nullable = false)
    @ColumnDefault("1")
    private Boolean hasDemo;
    
    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
    
 // --- Thêm vào cuối GameEntity ---

    // Giả sử bạn đã tạo GameTagEntity (id, code, name)
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "game_tag_map",
        schema = "game",
        joinColumns = @JoinColumn(name = "game_id"),
        inverseJoinColumns = @JoinColumn(name = "tag_id")
    )
    private java.util.Set<GameTagEntity> tags; // Cần tạo thêm class GameTagEntity

    // User yêu thích game này
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "user_favorites",
        schema = "game",
        joinColumns = @JoinColumn(name = "game_id"),
        inverseJoinColumns = @JoinColumn(name = "user_id")
    )
    private java.util.Set<sopvn.demo.core.entity.UserEntity> favoritedByUsers;
}