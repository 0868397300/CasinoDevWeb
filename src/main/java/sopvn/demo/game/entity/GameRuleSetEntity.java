package sopvn.demo.game.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.ColumnDefault;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import java.time.LocalDateTime;

@Entity
@Table(name = "game_rule_sets", schema = "game",
       uniqueConstraints = @UniqueConstraint(columnNames = {"game_id", "version"}))
@Data
@EntityListeners(AuditingEntityListener.class)
public class GameRuleSetEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "game_id", nullable = false)
    private GameEntity game;

    @Column(name = "version",nullable = false)
    private Integer version;

    @Column(name = "config_json", nullable = false, columnDefinition = "nvarchar(max)")
    private String configJson;

    @Column(name = "is_active", nullable = false)
    @ColumnDefault("0")
    private Boolean isActive;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}