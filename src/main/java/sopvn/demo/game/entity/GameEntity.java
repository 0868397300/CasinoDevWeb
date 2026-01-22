package sopvn.demo.game.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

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
	
	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "id")
    private Long id;

    @Column(name = "code",nullable = false, unique = true, length = 80)
    private String code;

    @Column(name = "name",nullable = false, length = 150)
    private String name;

    // Mapping các khóa ngoại (Foreign Keys)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id", nullable = false)
    private GameCategoryEntity category;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "provider_id", nullable = false) 
    private GameProviderEntity provider; 

    @ManyToOne(fetch = FetchType.LAZY)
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