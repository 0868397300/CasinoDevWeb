package sopvn.demo.game.entity;

import jakarta.persistence.*;
import lombok.*;

import java.io.Serializable;

@Entity
@Table(name = "game_tag_map", schema = "game")
@Data
public class GameTagMapEntity {

    @EmbeddedId
    private GameTagMapId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("gameId")
    @JoinColumn(name = "game_id", nullable = false)
    private GameEntity game;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("tagId")
    @JoinColumn(name = "tag_id", nullable = false)
    private GameTagEntity gameTag;

    public GameEntity getGame() {
		return game;
	}

	public void setGame(GameEntity game) {
		this.game = game;
	}

	public GameTagEntity getGameTag() {
		return gameTag;
	}

	public void setGameTag(GameTagEntity gameTag) {
		this.gameTag = gameTag;
	}
	
	public GameTagMapId getId() {
		return id;
	}

	public void setId(GameTagMapId id) {
		this.id = id;
	}

	// ----- ID class -----
    @Embeddable
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GameTagMapId implements Serializable {

        @Column(name = "game_id")
        private Long gameId;

        @Column(name = "tag_id")
        private Long tagId;
    }
}