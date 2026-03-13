package sopvn.demo.game.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "tbl_rng_game_state", uniqueConstraints = {
        @UniqueConstraint(name = "uk_rng_game_state_user_game", columnNames = {"user_id", "game_code"})
})
public class RngGameState {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name="user_id", nullable = false)
    private Long userId;

    @Column(name="game_code", nullable = false, length = 50)
    private String gameCode;

    @Lob
    @Column(name="state_json", nullable = false)
    private String stateJson;

    @Column(name="updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public RngGameState() {}

    public RngGameState(Long userId, String gameCode, String stateJson) {
        this.userId = userId;
        this.gameCode = gameCode;
        this.stateJson = stateJson;
        this.updatedAt = Instant.now();
    }

    @PreUpdate
    @PrePersist
    public void touch() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getGameCode() { return gameCode; }
    public String getStateJson() { return stateJson; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void setUserId(Long userId) { this.userId = userId; }
    public void setGameCode(String gameCode) { this.gameCode = gameCode; }
    public void setStateJson(String stateJson) { this.stateJson = stateJson; }
}