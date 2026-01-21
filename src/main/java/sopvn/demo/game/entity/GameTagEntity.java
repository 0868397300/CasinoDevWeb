package sopvn.demo.game.entity;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Table(name = "game_tags", schema = "game")
@Data
public class GameTagEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "code",nullable = false, unique = true, length = 50)
    private String code;

    @Column(name = "name",nullable = false, length = 100)
    private String name;
}