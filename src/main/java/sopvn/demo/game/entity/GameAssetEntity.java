package sopvn.demo.game.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.ColumnDefault;

@Entity
@Table(name = "game_assets", schema = "game")
@Data
public class GameAssetEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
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