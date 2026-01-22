package sopvn.demo.game.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.ColumnDefault;

@Entity
@Table(name = "game_types", schema = "game")
@Data
public class GameTypeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "code",nullable = false, unique = true, length = 50)
    private String code; // SLOTS, LIVE_CASINO, MINIGAME

    @Column(name = "name",nullable = false, length = 100)
    private String name;

    @Column(name = "description",length = 500)
    private String description;

    @Column(name = "is_active", nullable = false)
    @ColumnDefault("1")
    private Boolean isActive;
}