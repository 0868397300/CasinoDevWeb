package sopvn.demo.game.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.ColumnDefault;

@Entity
@Table(name = "game_assets", schema = "game")
@Data
public class GameAssetEntity {

    public GameAssetEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public GameAssetEntity(Long id, GameEntity game, String type, String url, Integer sortOrder) {
		super();
		this.id = id;
		this.game = game;
		this.type = type;
		this.url = url;
		this.sortOrder = sortOrder;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public GameEntity getGame() {
		return game;
	}

	public void setGame(GameEntity game) {
		this.game = game;
	}

	public String getType() {
		return type;
	}

	public void setType(String type) {
		this.type = type;
	}

	public String getUrl() {
		return url;
	}

	public void setUrl(String url) {
		this.url = url;
	}

	public Integer getSortOrder() {
		return sortOrder;
	}

	public void setSortOrder(Integer sortOrder) {
		this.sortOrder = sortOrder;
	}

	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "game_id", nullable = false)
    private GameEntity game;

    @Column(name = "type",nullable = false, length = 20)
    private String type; // THUMBNAIL, BANNER, SCREENSHOT

    @Column(name = "url",nullable = false, length = 500)
    private String url;

    @Column(name = "sort_order", nullable = false)
    @ColumnDefault("0")
    private Integer sortOrder;
}