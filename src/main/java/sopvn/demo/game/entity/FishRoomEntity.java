package sopvn.demo.game.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "fish_room_configs", schema = "game")
public class FishRoomEntity {
	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "room_id", nullable = false)
    private Long roomId;

    @Column(name = "scene_code", length = 50)
    private String sceneCode;

    @Column(name = "scene_name", length = 150)
    private String sceneName;

    @Column(name = "bet_step")
    private Long betStep;

    @Column(name = "min_cannon_level")
    private Integer minCannonLevel;

    @Column(name = "max_cannon_level")
    private Integer maxCannonLevel;

    @Column(name = "speed_jackpot_unlock_bet")
    private Long speedJackpotUnlockBet;

    @Column(name = "mega_jackpot_unlock_bet")
    private Long megaJackpotUnlockBet;

    @Column(name = "lucky_jackpot_unlock_bet")
    private Long luckyJackpotUnlockBet;

    @Column(name = "auto_fire_enabled")
    private Boolean autoFireEnabled;

    @Column(name = "lock_target_enabled")
    private Boolean lockTargetEnabled;

    @Column(name = "fury_mode_enabled")
    private Boolean furyModeEnabled;

    @Column(name = "freeze_skill_enabled")
    private Boolean freezeSkillEnabled;

    @Column(name = "lightning_skill_enabled")
    private Boolean lightningSkillEnabled;

    @Column(name = "drill_bullet_enabled")
    private Boolean drillBulletEnabled;

    @Column(name = "event_point_rate")
    private java.math.BigDecimal eventPointRate;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public FishRoomEntity() {
    }

    public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public Long getRoomId() {
        return roomId;
    }

    public void setRoomId(Long roomId) {
        this.roomId = roomId;
    }

    public String getSceneCode() {
        return sceneCode;
    }

    public void setSceneCode(String sceneCode) {
        this.sceneCode = sceneCode;
    }

    public String getSceneName() {
        return sceneName;
    }

    public void setSceneName(String sceneName) {
        this.sceneName = sceneName;
    }

    public Long getBetStep() {
        return betStep;
    }

    public void setBetStep(Long betStep) {
        this.betStep = betStep;
    }

    public Integer getMinCannonLevel() {
        return minCannonLevel;
    }

    public void setMinCannonLevel(Integer minCannonLevel) {
        this.minCannonLevel = minCannonLevel;
    }

    public Integer getMaxCannonLevel() {
        return maxCannonLevel;
    }

    public void setMaxCannonLevel(Integer maxCannonLevel) {
        this.maxCannonLevel = maxCannonLevel;
    }

    public Long getSpeedJackpotUnlockBet() {
        return speedJackpotUnlockBet;
    }

    public void setSpeedJackpotUnlockBet(Long speedJackpotUnlockBet) {
        this.speedJackpotUnlockBet = speedJackpotUnlockBet;
    }
public Long getMegaJackpotUnlockBet() {
        return megaJackpotUnlockBet;
    }

    public void setMegaJackpotUnlockBet(Long megaJackpotUnlockBet) {
        this.megaJackpotUnlockBet = megaJackpotUnlockBet;
    }

    public Long getLuckyJackpotUnlockBet() {
        return luckyJackpotUnlockBet;
    }

    public void setLuckyJackpotUnlockBet(Long luckyJackpotUnlockBet) {
        this.luckyJackpotUnlockBet = luckyJackpotUnlockBet;
    }

    public Boolean getAutoFireEnabled() {
        return autoFireEnabled;
    }

    public void setAutoFireEnabled(Boolean autoFireEnabled) {
        this.autoFireEnabled = autoFireEnabled;
    }

    public Boolean getLockTargetEnabled() {
        return lockTargetEnabled;
    }

    public void setLockTargetEnabled(Boolean lockTargetEnabled) {
        this.lockTargetEnabled = lockTargetEnabled;
    }

    public Boolean getFuryModeEnabled() {
        return furyModeEnabled;
    }

    public void setFuryModeEnabled(Boolean furyModeEnabled) {
        this.furyModeEnabled = furyModeEnabled;
    }

    public Boolean getFreezeSkillEnabled() {
        return freezeSkillEnabled;
    }

    public void setFreezeSkillEnabled(Boolean freezeSkillEnabled) {
        this.freezeSkillEnabled = freezeSkillEnabled;
    }

    public Boolean getLightningSkillEnabled() {
        return lightningSkillEnabled;
    }

    public void setLightningSkillEnabled(Boolean lightningSkillEnabled) {
        this.lightningSkillEnabled = lightningSkillEnabled;
    }

    public Boolean getDrillBulletEnabled() {
        return drillBulletEnabled;
    }

    public void setDrillBulletEnabled(Boolean drillBulletEnabled) {
        this.drillBulletEnabled = drillBulletEnabled;
    }

    public java.math.BigDecimal getEventPointRate() {
        return eventPointRate;
    }

    public void setEventPointRate(java.math.BigDecimal eventPointRate) {
        this.eventPointRate = eventPointRate;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}