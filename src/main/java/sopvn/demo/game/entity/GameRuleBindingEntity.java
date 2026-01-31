package sopvn.demo.game.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import java.time.LocalDateTime;

@Entity
@Table(name = "game_rule_bindings", schema = "game")
@Data
@EntityListeners(AuditingEntityListener.class)
public class GameRuleBindingEntity {

    public GameRuleBindingEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public GameRuleBindingEntity(Long id, GameEntity game, GameRoomEntity room, GameRuleSetEntity ruleSet,
			OddsProfileEntity oddsProfile, LocalDateTime createdAt) {
		super();
		this.id = id;
		this.game = game;
		this.room = room;
		this.ruleSet = ruleSet;
		this.oddsProfile = oddsProfile;
		this.createdAt = createdAt;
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

	public GameRoomEntity getRoom() {
		return room;
	}

	public void setRoom(GameRoomEntity room) {
		this.room = room;
	}

	public GameRuleSetEntity getRuleSet() {
		return ruleSet;
	}

	public void setRuleSet(GameRuleSetEntity ruleSet) {
		this.ruleSet = ruleSet;
	}

	public OddsProfileEntity getOddsProfile() {
		return oddsProfile;
	}

	public void setOddsProfile(OddsProfileEntity oddsProfile) {
		this.oddsProfile = oddsProfile;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "game_id", nullable = false)
    private GameEntity game;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_id")
    private GameRoomEntity room;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ruleset_id", nullable = false)
    private GameRuleSetEntity ruleSet;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "odds_profile_id")
    private OddsProfileEntity oddsProfile;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}