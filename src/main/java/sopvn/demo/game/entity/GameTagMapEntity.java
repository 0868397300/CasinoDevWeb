package sopvn.demo.game.entity;

import java.io.Serializable;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import sopvn.demo.game.entity.UserRecentGameEntity.UserRecentGameId;

@Entity
@Table(name = "game_tag_map", schema = "game")
@Data
public class GameTagMapEntity {

	public GameTagMapEntity() {
		
	}

    public GameTagMapEntity(GameTagEntity gameTag, GameEntity game) {
		super();
		this.gameTag = gameTag;
		this.game = game;
	}

	public GameTagEntity getGameTag() {
		return gameTag;
	}

	public void setGameTag(GameTagEntity gameTag) {
		this.gameTag = gameTag;
	}

	public GameEntity getGame() {
		return game;
	}

	public void setGame(GameEntity game) {
		this.game = game;
	}
	@EmbeddedId
    private gameTagMapId id;
	@ManyToOne
    @MapsId("tagId")
    @JoinColumn(name = "tag_id")
    private GameTagEntity gameTag;

    @ManyToOne
    @MapsId("gameId")
    @JoinColumn(name = "game_id")
    private GameEntity game;
    @Embeddable
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class gameTagMapId implements Serializable {
        @Column(name = "tag_id")
        private Long tagId;
        
        @Column(name = "game_id")
        private Long gameId;
    }
}