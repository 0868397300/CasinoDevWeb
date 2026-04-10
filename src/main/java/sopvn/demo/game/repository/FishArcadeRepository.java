package sopvn.demo.game.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class FishArcadeRepository {

    @PersistenceContext
    private EntityManager em;

    @PersistenceContext(unitName = "history")
    private EntityManager historyEm;

    private final TransactionTemplate historyTx;

    public FishArcadeRepository(@Qualifier("historyTransactionManager") org.springframework.transaction.PlatformTransactionManager historyTm) {
        this.historyTx = new TransactionTemplate(historyTm);
    }

    public record FishRoomRow(
            Long roomId,
            String roomCode,
            String roomName,
            Long minBet,
            Long maxBet,
            String mode,
            String sceneCode,
            String sceneName,
            Long betStep,
            Integer minCannonLevel,
            Integer maxCannonLevel,
            boolean autoFireEnabled,
            boolean lockTargetEnabled,
            boolean furyModeEnabled,
            boolean freezeSkillEnabled,
            boolean lightningSkillEnabled,
            boolean drillBulletEnabled,
            Long speedUnlockBet,
            Long megaUnlockBet,
            Long luckyUnlockBet,
            BigDecimal eventPointRate
    ) {}

    public record FishTargetRow(
            String targetCode,
            String name,
            String targetGroup,
            String spriteKey,
            Integer helpPageNo,
            Integer helpSortOrder,
            Integer sortOrder,
            Integer baseHpMin,
            Integer baseHpMax,
            BigDecimal payoutMinMult,
            BigDecimal payoutMaxMult,
            String rewardMode,
            String rewardConfigJson,
            String jackpotTierCode,
            Integer spawnWeight,
            Integer eventPointReward,
            String description
    ) {}

    public record FishSkillRow(
            String skillCode,
            String name,
            String skillType,
            Integer energyCost,
            Long chipCost,
            Integer cooldownMs,
            BigDecimal effectValue,
            Integer durationMs,
            Integer unlockCannonLevel,
            boolean active,
            String description
    ) {}

    public record FishJackpotTierRow(
            Long id,
            Long roomId,
            String tierCode,
            String name,
            Long unlockMinBet,
            BigDecimal contributionRate,
            Long basePoolBalance,
            Long currentPoolBalance,
            Long resetPoolBalance,
            boolean active
    ) {}

    public record FishRoomConfigRow(
            Long roomId,
            String roomCode,
            String roomName,
            String sceneCode,
            String sceneName,
            Long minBet,
            Long maxBet,
            Long betStep,
            Integer minCannonLevel,
            Integer maxCannonLevel,
            boolean autoFireEnabled,
            boolean lockTargetEnabled,
            boolean furyModeEnabled,
            boolean freezeSkillEnabled,
            boolean lightningSkillEnabled,
            boolean drillBulletEnabled,
            Long speedUnlock,
            Long megaUnlock,
            Long luckyUnlock,
            BigDecimal eventPointRate
    ) {}

    @Transactional(readOnly = true)
    public List<FishRoomRow> listRooms(String gameCode) {
        try {
            List<Object[]> rows = em.createNativeQuery(
                    "SELECT r.id, r.room_code, r.name, r.min_bet, r.max_bet, r.mode, " +
                            "ISNULL(cfg.scene_code, r.room_code), ISNULL(cfg.scene_name, r.name), " +
                            "ISNULL(cfg.bet_step, 1), ISNULL(cfg.min_cannon_level, 1), ISNULL(cfg.max_cannon_level, 10), " +
                            "ISNULL(cfg.auto_fire_enabled, 1), ISNULL(cfg.lock_target_enabled, 1), ISNULL(cfg.fury_mode_enabled, 1), " +
                            "ISNULL(cfg.freeze_skill_enabled, 1), ISNULL(cfg.lightning_skill_enabled, 1), ISNULL(cfg.drill_bullet_enabled, 1), " +
                            "ISNULL(cfg.speed_jackpot_unlock_bet, 20), ISNULL(cfg.mega_jackpot_unlock_bet, 60), ISNULL(cfg.lucky_jackpot_unlock_bet, 100) " +
                            "FROM game.game_rooms r " +
                            "JOIN game.games g ON g.id = r.game_id " +
                            "LEFT JOIN game.fish_room_configs cfg ON cfg.room_id = r.id " +
                            "WHERE g.code = ? AND r.status = N'ACTIVE' " +
                            "ORDER BY r.room_code ASC")
                    .setParameter(1, gameCode)
                    .getResultList();
            if (rows.isEmpty()) {
                return fallbackRooms();
            }
            List<FishRoomRow> out = new ArrayList<>();
            for (Object[] r : rows) {
                out.add(new FishRoomRow(
                        ((Number) r[0]).longValue(),
                        String.valueOf(r[1]),
                        String.valueOf(r[2]),
                        ((Number) r[3]).longValue(),
                        ((Number) r[4]).longValue(),
                        String.valueOf(r[5]),
                        String.valueOf(r[6]),
                        String.valueOf(r[7]),
                        ((Number) r[8]).longValue(),
                        ((Number) r[9]).intValue(),
                        ((Number) r[10]).intValue(),
                        bool(r[11]),
                        bool(r[12]),
                        bool(r[13]),
                        bool(r[14]),
                        bool(r[15]),
                        bool(r[16]),
                        ((Number) r[17]).longValue(),
                        ((Number) r[18]).longValue(),
                        ((Number) r[19]).longValue(),
                        new BigDecimal("0.05")
                ));
            }
            return out;
        } catch (Exception ex) {
            return fallbackRooms();
        }
    }

    @Transactional(readOnly = true)
    public List<FishTargetRow> listTargets(String gameCode) {
        try {
            List<Object[]> rows = em.createNativeQuery(
                    "SELECT t.target_code, t.name, t.target_group, t.sprite_key, t.help_page_no, t.help_sort_order, t.sort_order, " +
                            "t.base_hp_min, t.base_hp_max, t.payout_min_mult, t.payout_max_mult, t.reward_mode, t.reward_config_json, " +
                            "t.jackpot_tier_code, t.spawn_weight, CAST(0 AS INT) AS event_point_reward, t.description " +
                            "FROM game.fish_targets t " +
                            "JOIN game.games g ON g.id = t.game_id " +
                            "WHERE g.code = ? AND t.is_active = 1 " +
                            "ORDER BY t.sort_order ASC, t.target_code ASC")
                    .setParameter(1, gameCode)
                    .getResultList();
            if (rows.isEmpty()) {
                return fallbackTargets();
            }
            List<FishTargetRow> out = new ArrayList<>();
            for (Object[] r : rows) {
                out.add(new FishTargetRow(
                        String.valueOf(r[0]),
                        String.valueOf(r[1]),
                        String.valueOf(r[2]),
                        r[3] == null ? null : String.valueOf(r[3]),
                        ((Number) r[4]).intValue(),
                        ((Number) r[5]).intValue(),
                        ((Number) r[6]).intValue(),
                        ((Number) r[7]).intValue(),
                        ((Number) r[8]).intValue(),
                        toDecimal(r[9], BigDecimal.ONE),
                        toDecimal(r[10], BigDecimal.ONE),
                        String.valueOf(r[11]),
                        r[12] == null ? null : String.valueOf(r[12]),
                        r[13] == null ? null : String.valueOf(r[13]),
                        ((Number) r[14]).intValue(),
                        ((Number) r[15]).intValue(),
                        r[16] == null ? null : String.valueOf(r[16])
                ));
            }
            return out;
        } catch (Exception ex) {
            return fallbackTargets();
        }
    }

    @Transactional(readOnly = true)
    public List<FishSkillRow> listSkills(String gameCode) {
        try {
            List<Object[]> rows = em.createNativeQuery(
                    "SELECT s.skill_code, s.name, s.skill_type, s.energy_cost, s.chip_cost, s.cooldown_ms, s.effect_value, s.duration_ms, s.unlock_cannon_level, ISNULL(s.is_active, 1), s.description " +
                            "FROM game.fish_skills s " +
                            "JOIN game.games g ON g.id = s.game_id " +
                            "WHERE g.code = ? AND s.is_active = 1 " +
                            "ORDER BY s.unlock_cannon_level ASC, s.skill_code ASC")
                    .setParameter(1, gameCode)
                    .getResultList();
            if (rows.isEmpty()) {
                return fallbackSkills();
            }
            List<FishSkillRow> out = new ArrayList<>();
            for (Object[] r : rows) {
                out.add(new FishSkillRow(
                        String.valueOf(r[0]),
                        String.valueOf(r[1]),
                        String.valueOf(r[2]),
                        ((Number) r[3]).intValue(),
                        ((Number) r[4]).longValue(),
                        ((Number) r[5]).intValue(),
                        r[6] == null ? null : toDecimal(r[6], null),
                        r[7] == null ? null : ((Number) r[7]).intValue(),
                        ((Number) r[8]).intValue(),
                        bool(r[9]),
                        r[10] == null ? null : String.valueOf(r[10])
                ));
            }
            return out;
        } catch (Exception ex) {
            return fallbackSkills();
        }
    }

    @Transactional(readOnly = true)
    public List<FishJackpotTierRow> listJackpotTiers(String gameCode, Long roomId) {
        try {
            List<Object[]> rows = em.createNativeQuery(
                    "SELECT jt.id, jt.room_id, jt.tier_code, jt.name, jt.unlock_min_bet, jt.contribution_rate, jt.base_pool_balance, jt.current_pool_balance, jt.reset_pool_balance, jt.is_active " +
                            "FROM game.fish_jackpot_tiers jt " +
                            "JOIN game.games g ON g.id = jt.game_id " +
                            "WHERE g.code = ? AND jt.is_active = 1 AND (jt.room_id = ? OR jt.room_id IS NULL) " +
                            "ORDER BY CASE WHEN jt.room_id = ? THEN 0 ELSE 1 END, jt.unlock_min_bet ASC")
                    .setParameter(1, gameCode)
                    .setParameter(2, roomId)
                    .setParameter(3, roomId)
                    .getResultList();
            List<FishJackpotTierRow> out = new ArrayList<>();
            for (Object[] r : rows) {
                out.add(new FishJackpotTierRow(
                        ((Number) r[0]).longValue(),
                        r[1] == null ? null : ((Number) r[1]).longValue(),
                        String.valueOf(r[2]),
                        String.valueOf(r[3]),
                        ((Number) r[4]).longValue(),
                        toDecimal(r[5], new BigDecimal("0.005")),
                        ((Number) r[6]).longValue(),
                        ((Number) r[7]).longValue(),
                        ((Number) r[8]).longValue(),
                        bool(r[9])
                ));
            }
            return out;
        } catch (Exception ex) {
            return List.of();
        }
    }

    @Transactional(readOnly = true)
    public Long findLatestActiveSessionId(long userId, long gameId) {
        try {
            Object v = historyEm.createNativeQuery(
                            "SELECT TOP (1) id FROM game.game_sessions WHERE user_id=? AND game_id=? AND status<>N'ENDED' ORDER BY id DESC")
                    .setParameter(1, userId)
                    .setParameter(2, gameId)
                    .getSingleResult();
            return v == null ? null : ((Number) v).longValue();
        } catch (NoResultException ex) {
            return null;
        }
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public long findOrCreateOpenRound(long gameId, long roomId) {
        List<?> rows = historyEm.createNativeQuery(
                        "SELECT TOP (1) id FROM game.game_rounds WHERE game_id=? AND room_id=? AND status IN (N'OPEN', N'BETTING', N'IN_PROGRESS') ORDER BY id DESC")
                .setParameter(1, gameId)
                .setParameter(2, roomId)
                .getResultList();
        if (rows != null && !rows.isEmpty()) {
            return ((Number) rows.getFirst()).longValue();
        }
        Object nextObj = historyEm.createNativeQuery(
                        "SELECT ISNULL(MAX(round_no),0)+1 FROM game.game_rounds WITH (UPDLOCK, HOLDLOCK) WHERE game_id=? AND room_id=?")
                .setParameter(1, gameId)
                .setParameter(2, roomId)
                .getSingleResult();
        long nextNo = nextObj == null ? 1L : ((Number) nextObj).longValue();
        Object idObj = historyEm.createNativeQuery(
                        "INSERT INTO game.game_rounds(game_id, room_id, round_no, status, opened_at) OUTPUT INSERTED.id VALUES (?,?,?,?,SYSUTCDATETIME())")
                .setParameter(1, gameId)
                .setParameter(2, roomId)
                .setParameter(3, nextNo)
                .setParameter(4, "OPEN")
                .getSingleResult();
        return ((Number) idObj).longValue();
    }

    @Transactional(transactionManager = "historyTransactionManager", readOnly = true)
    public long findRoundNo(long roundId) {
        Object v = historyEm.createNativeQuery("SELECT round_no FROM game.game_rounds WHERE id=?")
                .setParameter(1, roundId)
                .getSingleResult();
        return v == null ? 0L : ((Number) v).longValue();
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public void ensureSessionStats(long sessionId, long gameId, long roomId, long userId, LocalDateTime startedAt) {
        historyEm.createNativeQuery(
                        "IF NOT EXISTS (SELECT 1 FROM game.fish_session_stats WHERE session_id=?) " +
                                "INSERT INTO game.fish_session_stats(session_id, game_id, room_id, user_id, started_at, updated_at) VALUES (?,?,?,?,?,SYSUTCDATETIME())")
                .setParameter(1, sessionId)
                .setParameter(2, sessionId)
                .setParameter(3, gameId)
                .setParameter(4, roomId)
                .setParameter(5, userId)
                .setParameter(6, startedAt)
                .executeUpdate();
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public long createFireBatch(long sessionId,
                                long gameId,
                                long roomId,
                                long userId,
                                String fireMode,
                                int cannonLevel,
                                int bulletCount,
                                long totalStake,
                                String resultJson) {
        Object nextObj = historyEm.createNativeQuery(
                        "SELECT ISNULL(MAX(batch_no),0)+1 FROM game.fish_fire_batches WITH (UPDLOCK, HOLDLOCK) WHERE session_id=?")
                .setParameter(1, sessionId)
                .getSingleResult();
        long nextBatch = nextObj == null ? 1L : ((Number) nextObj).longValue();
        Object idObj = historyEm.createNativeQuery(
                        "INSERT INTO game.fish_fire_batches(session_id, game_id, room_id, user_id, batch_no, fire_mode, cannon_level, bullet_count, total_stake, started_at, result_json) OUTPUT INSERTED.id " +
                                "VALUES (?,?,?,?,?,?,?,?,?,SYSUTCDATETIME(),?)")
                .setParameter(1, sessionId)
                .setParameter(2, gameId)
                .setParameter(3, roomId)
                .setParameter(4, userId)
                .setParameter(5, nextBatch)
                .setParameter(6, fireMode)
                .setParameter(7, cannonLevel)
                .setParameter(8, bulletCount)
                .setParameter(9, totalStake)
                .setParameter(10, resultJson)
                .getSingleResult();
        return ((Number) idObj).longValue();
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public void settleFireBatch(long fireBatchId, int hitCount, long totalPayout, String resultJson) {
        historyEm.createNativeQuery(
                        "UPDATE game.fish_fire_batches SET hit_count=?, total_payout=?, ended_at=SYSUTCDATETIME(), settled_at=SYSUTCDATETIME(), result_json=? WHERE id=?")
                .setParameter(1, hitCount)
                .setParameter(2, totalPayout)
                .setParameter(3, resultJson)
                .setParameter(4, fireBatchId)
                .executeUpdate();
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public void insertKillLog(long fireBatchId,
                              long sessionId,
                              long gameId,
                              long roomId,
                              long userId,
                              String targetCode,
                              String targetName,
                              String targetGroup,
                              int cannonLevel,
                              int shotsSpent,
                              long stakeSpent,
                              long basePayout,
                              String jackpotTierCode,
                              long jackpotAmount,
                              int eventPointsEarned,
                              String resultJson) {
        historyEm.createNativeQuery(
                        "INSERT INTO game.fish_kill_logs(fire_batch_id, session_id, game_id, room_id, user_id, target_code, target_name, target_group, cannon_level, shots_spent, stake_spent, base_payout, jackpot_tier_code, jackpot_amount, event_points_earned, killed_at, result_json) " +
                                "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)")
                .setParameter(1, fireBatchId)
                .setParameter(2, sessionId)
                .setParameter(3, gameId)
                .setParameter(4, roomId)
                .setParameter(5, userId)
                .setParameter(6, targetCode)
                .setParameter(7, targetName)
                .setParameter(8, targetGroup)
                .setParameter(9, cannonLevel)
                .setParameter(10, shotsSpent)
                .setParameter(11, stakeSpent)
                .setParameter(12, basePayout)
                .setParameter(13, jackpotTierCode)
                .setParameter(14, jackpotAmount)
                .setParameter(15, eventPointsEarned)
                .setParameter(16, LocalDateTime.now())
                .setParameter(17, resultJson)
                .executeUpdate();
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public void insertSkillUseLog(long sessionId,
                                  long gameId,
                                  long roomId,
                                  long userId,
                                  String skillCode,
                                  String skillName,
                                  long chipCost,
                                  int energyCost,
                                  long effectPayout,
                                  int eventPointsEarned,
                                  String resultJson) {
        historyEm.createNativeQuery(
                        "INSERT INTO game.fish_skill_use_logs(session_id, game_id, room_id, user_id, skill_code, skill_name, chip_cost, energy_cost, effect_payout, event_points_earned, used_at, result_json) " +
                                "VALUES (?,?,?,?,?,?,?,?,?,?,SYSUTCDATETIME(),?)")
                .setParameter(1, sessionId)
                .setParameter(2, gameId)
                .setParameter(3, roomId)
                .setParameter(4, userId)
                .setParameter(5, skillCode)
                .setParameter(6, skillName)
                .setParameter(7, chipCost)
                .setParameter(8, energyCost)
                .setParameter(9, effectPayout)
                .setParameter(10, eventPointsEarned)
                .setParameter(11, resultJson)
                .executeUpdate();
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public void updateSessionStats(long sessionId,
                                   long bulletsDelta,
                                   long stakeDelta,
                                   long basePayoutDelta,
                                   long jackpotPayoutDelta,
                                   long killsDelta,
                                   long bossKillsDelta,
                                   long skillUsesDelta,
                                   long eventPointsDelta) {
        historyEm.createNativeQuery(
                        "UPDATE game.fish_session_stats SET total_bullets = total_bullets + ?, total_stake = total_stake + ?, total_base_payout = total_base_payout + ?, total_jackpot_payout = total_jackpot_payout + ?, total_kills = total_kills + ?, total_boss_kills = total_boss_kills + ?, total_skill_uses = total_skill_uses + ?, total_event_points = total_event_points + ?, updated_at = SYSUTCDATETIME() WHERE session_id=?")
                .setParameter(1, bulletsDelta)
                .setParameter(2, stakeDelta)
                .setParameter(3, basePayoutDelta)
                .setParameter(4, jackpotPayoutDelta)
                .setParameter(5, killsDelta)
                .setParameter(6, bossKillsDelta)
                .setParameter(7, skillUsesDelta)
                .setParameter(8, eventPointsDelta)
                .setParameter(9, sessionId)
                .executeUpdate();
    }

    @Transactional(transactionManager = "historyTransactionManager", readOnly = true)
    public List<Map<String, Object>> findRecentKillFeed(long roomId, int limit) {
        int top = Math.max(1, limit);
        List<Object[]> rows = historyEm.createNativeQuery(
                        "SELECT TOP (" + top + ") target_name, target_group, base_payout, jackpot_amount, event_points_earned, killed_at " +
                                "FROM game.fish_kill_logs WHERE room_id=? ORDER BY id DESC")
                .setParameter(1, roomId)
                .getResultList();
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object[] r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("targetName", r[0]);
            m.put("targetGroup", r[1]);
            m.put("basePayout", ((Number) r[2]).longValue());
            m.put("jackpotAmount", ((Number) r[3]).longValue());
            m.put("eventPointsEarned", ((Number) r[4]).intValue());
            m.put("killedAt", toLocalDateTime(r[5]) == null ? null : toLocalDateTime(r[5]).toString());
            out.add(m);
        }
        return out;
    }

    @Transactional(readOnly = true)
    public FishJackpotTierRow findJackpotTier(String gameCode, Long roomId, String tierCode) {
        try {
            Object[] r = (Object[]) em.createNativeQuery(
                            "SELECT TOP (1) jt.id, jt.room_id, jt.tier_code, jt.name, jt.unlock_min_bet, jt.contribution_rate, jt.base_pool_balance, jt.current_pool_balance, jt.reset_pool_balance, jt.is_active " +
                                    "FROM game.fish_jackpot_tiers jt JOIN game.games g ON g.id = jt.game_id " +
                                    "WHERE g.code=? AND jt.tier_code=? AND (jt.room_id=? OR jt.room_id IS NULL) AND jt.is_active = 1 " +
                                    "ORDER BY CASE WHEN jt.room_id=? THEN 0 ELSE 1 END")
                    .setParameter(1, gameCode)
                    .setParameter(2, tierCode)
                    .setParameter(3, roomId)
                    .setParameter(4, roomId)
                    .getSingleResult();
            return new FishJackpotTierRow(
                    ((Number) r[0]).longValue(),
                    r[1] == null ? null : ((Number) r[1]).longValue(),
                    String.valueOf(r[2]),
                    String.valueOf(r[3]),
                    ((Number) r[4]).longValue(),
                    toDecimal(r[5], new BigDecimal("0.005")),
                    ((Number) r[6]).longValue(),
                    ((Number) r[7]).longValue(),
                    ((Number) r[8]).longValue(),
                    bool(r[9])
            );
        } catch (Exception ex) {
            return null;
        }
    }

    @Transactional
    public void addJackpotContribution(long tierId, long amount) {
        if (amount <= 0) return;
        em.createNativeQuery("UPDATE game.fish_jackpot_tiers SET current_pool_balance = current_pool_balance + ?, updated_at = SYSUTCDATETIME() WHERE id=?")
                .setParameter(1, amount)
                .setParameter(2, tierId)
                .executeUpdate();
    }

    @Transactional
    public void resetJackpotAfterWin(long tierId, long resetBalance) {
        em.createNativeQuery("UPDATE game.fish_jackpot_tiers SET current_pool_balance = ?, updated_at = SYSUTCDATETIME() WHERE id=?")
                .setParameter(1, resetBalance)
                .setParameter(2, tierId)
                .executeUpdate();
    }

    @Transactional
    public void addEventPoints(long userId, long gameId, int amount, String refType, Long refId, String note) {
        if (amount <= 0) return;
        try {
            List<Object[]> events = em.createNativeQuery(
                            "SELECT TOP (1) e.id, e.point_currency_code FROM game.fish_events e WHERE e.game_id=? AND e.status=N'ACTIVE' AND e.start_at <= SYSUTCDATETIME() AND e.end_at >= SYSUTCDATETIME() ORDER BY e.id DESC")
                    .setParameter(1, gameId)
                    .getResultList();
            if (events == null || events.isEmpty()) return;
            long eventId = ((Number) events.getFirst()[0]).longValue();
            String currencyCode = String.valueOf(events.getFirst()[1]);

            em.createNativeQuery(
                            "IF NOT EXISTS (SELECT 1 FROM game.fish_user_event_balances WHERE user_id=? AND event_id=?) " +
                                    "INSERT INTO game.fish_user_event_balances(user_id, event_id, point_balance, lifetime_earned, lifetime_spent, updated_at) VALUES (?,?,0,0,0,SYSUTCDATETIME())")
                    .setParameter(1, userId)
                    .setParameter(2, eventId)
                    .setParameter(3, userId)
                    .setParameter(4, eventId)
                    .executeUpdate();

            em.createNativeQuery(
                            "UPDATE game.fish_user_event_balances SET point_balance = point_balance + ?, lifetime_earned = lifetime_earned + ?, updated_at = SYSUTCDATETIME() WHERE user_id=? AND event_id=?")
                    .setParameter(1, amount)
                    .setParameter(2, amount)
                    .setParameter(3, userId)
                    .setParameter(4, eventId)
                    .executeUpdate();

            List<?> hasLedgerTable = em.createNativeQuery("SELECT 1 FROM sys.objects WHERE object_id = OBJECT_ID(N'game.fish_event_point_ledger') AND type = 'U'")
                    .getResultList();
            if (hasLedgerTable != null && !hasLedgerTable.isEmpty()) {
                em.createNativeQuery(
                                "INSERT INTO game.fish_event_point_ledger(event_id, user_id, point_currency_code, direction, amount, ref_type, ref_id, note, created_at) VALUES (?,?,?,?,?,?,?,?,SYSUTCDATETIME())")
                        .setParameter(1, eventId)
                        .setParameter(2, userId)
                        .setParameter(3, currencyCode)
                        .setParameter(4, "CREDIT")
                        .setParameter(5, amount)
                        .setParameter(6, refType)
                        .setParameter(7, refId)
                        .setParameter(8, note)
                        .executeUpdate();
            }
        } catch (Exception ignored) {
        }
    }


    @Transactional(readOnly = true)
    public List<FishRoomConfigRow> listRoomConfigs(String gameCode) {
        List<FishRoomConfigRow> out = new ArrayList<>();
        for (FishRoomRow row : listRooms(gameCode)) {
            out.add(new FishRoomConfigRow(
                    row.roomId(),
                    row.roomCode(),
                    row.roomName(),
                    row.sceneCode(),
                    row.sceneName(),
                    row.minBet(),
                    row.maxBet(),
                    row.betStep(),
                    row.minCannonLevel(),
                    row.maxCannonLevel(),
                    row.autoFireEnabled(),
                    row.lockTargetEnabled(),
                    row.furyModeEnabled(),
                    row.freezeSkillEnabled(),
                    row.lightningSkillEnabled(),
                    row.drillBulletEnabled(),
                    row.speedUnlockBet(),
                    row.megaUnlockBet(),
                    row.luckyUnlockBet(),
                    row.eventPointRate()
            ));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public List<FishJackpotTierRow> listJackpotTiers(String gameCode) {
        return listJackpotTiers(gameCode, null);
    }

    @Transactional(readOnly = true)
    public long getUserItemQuantity(long userId, String itemCode) {
        try {
            Object v = em.createNativeQuery("SELECT TOP (1) quantity FROM game.fish_user_items WHERE user_id=? AND item_code=?")
                    .setParameter(1, userId)
                    .setParameter(2, itemCode)
                    .getSingleResult();
            return v == null ? 0L : ((Number) v).longValue();
        } catch (Exception ex) {
            return 0L;
        }
    }

    @Transactional
    public void addUserItemQuantity(long userId, String itemCode, String itemName, String itemType, long quantity, String sourceType) {
        if (quantity <= 0L) return;
        em.createNativeQuery(
                        "IF NOT EXISTS (SELECT 1 FROM game.fish_user_items WHERE user_id=? AND item_code=?) " +
                                "INSERT INTO game.fish_user_items(user_id, item_code, item_name, item_type, quantity, source_type, created_at, updated_at) " +
                                "VALUES (?,?,?,?,0,?,SYSUTCDATETIME(),SYSUTCDATETIME())")
                .setParameter(1, userId)
                .setParameter(2, itemCode)
                .setParameter(3, userId)
                .setParameter(4, itemCode)
                .setParameter(5, itemName)
                .setParameter(6, itemType)
                .setParameter(7, sourceType)
                .executeUpdate();

        em.createNativeQuery("UPDATE game.fish_user_items SET quantity = quantity + ?, updated_at = SYSUTCDATETIME(), source_type=? WHERE user_id=? AND item_code=?")
                .setParameter(1, quantity)
                .setParameter(2, sourceType)
                .setParameter(3, userId)
                .setParameter(4, itemCode)
                .executeUpdate();
    }

    @Transactional
    public void incrementJackpotTier(long gameId, String tierCode, long contribution) {
        if (contribution <= 0L) return;
        em.createNativeQuery(
                        "UPDATE game.fish_jackpot_tiers SET current_pool_balance = current_pool_balance + ?, updated_at = SYSUTCDATETIME() " +
                                "WHERE game_id=? AND tier_code=?")
                .setParameter(1, contribution)
                .setParameter(2, gameId)
                .setParameter(3, tierCode)
                .executeUpdate();
    }

    @Transactional
    public void payoutJackpot(long gameId, String tierCode, long winAmount, long resetAmount) {
        em.createNativeQuery(
                        "UPDATE game.fish_jackpot_tiers SET current_pool_balance = ?, updated_at = SYSUTCDATETIME() " +
                                "WHERE game_id=? AND tier_code=?")
                .setParameter(1, resetAmount)
                .setParameter(2, gameId)
                .setParameter(3, tierCode)
                .executeUpdate();
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public void initSessionStatsIfMissing(long sessionId, long gameId, long roomId, long userId, LocalDateTime startedAt) {
        ensureSessionStats(sessionId, gameId, roomId, userId, startedAt);
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public long createFireBatch(long sessionId,
                                long gameId,
                                long roomId,
                                long userId,
                                long batchNo,
                                String fireMode,
                                int cannonLevel,
                                int bulletCount,
                                long totalStake,
                                LocalDateTime startedAt,
                                String resultJson) {
        return createFireBatch(sessionId, gameId, roomId, userId, fireMode, cannonLevel, bulletCount, totalStake, resultJson);
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public void settleFireBatch(long fireBatchId, int hitCount, long totalPayout, LocalDateTime endedAt, LocalDateTime settledAt, String resultJson) {
        settleFireBatch(fireBatchId, hitCount, totalPayout, resultJson);
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public void logKill(long fireBatchId,
                        long sessionId,
                        long gameId,
                        long roomId,
                        long userId,
                        String targetCode,
                        String targetName,
                        String targetGroup,
                        int cannonLevel,
                        int shotsSpent,
                        long stakeSpent,
                        long basePayout,
                        String jackpotTierCode,
                        long jackpotAmount,
                        int eventPointsEarned,
                        LocalDateTime killedAt,
                        String resultJson) {
        insertKillLog(fireBatchId, sessionId, gameId, roomId, userId, targetCode, targetName, targetGroup, cannonLevel, shotsSpent, stakeSpent, basePayout, jackpotTierCode, jackpotAmount, eventPointsEarned, resultJson);
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public void logSkillUse(long sessionId,
                            long gameId,
                            long roomId,
                            long userId,
                            String skillCode,
                            String skillName,
                            long chipCost,
                            int energyCost,
                            long effectPayout,
                            int eventPointsEarned,
                            LocalDateTime usedAt,
                            String resultJson) {
        insertSkillUseLog(sessionId, gameId, roomId, userId, skillCode, skillName, chipCost, energyCost, effectPayout, eventPointsEarned, resultJson);
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public void updateSessionStatsDelta(long sessionId,
                                        long bulletsDelta,
                                        long stakeDelta,
                                        long basePayoutDelta,
                                        long jackpotPayoutDelta,
                                        long killsDelta,
                                        long bossKillsDelta,
                                        long skillUsesDelta,
                                        long eventPointsDelta,
                                        LocalDateTime updatedAt) {
        updateSessionStats(sessionId, bulletsDelta, stakeDelta, basePayoutDelta, jackpotPayoutDelta, killsDelta, bossKillsDelta, skillUsesDelta, eventPointsDelta);
    }

    private static boolean bool(Object value) {
        if (value == null) return false;
        if (value instanceof Boolean b) return b;
        return ((Number) value).intValue() != 0;
    }

    private static BigDecimal toDecimal(Object value, BigDecimal fallback) {
        if (value == null) return fallback;
        if (value instanceof BigDecimal bd) return bd;
        if (value instanceof Number n) return BigDecimal.valueOf(n.doubleValue());
        return fallback;
    }

    private LocalDateTime toLocalDateTime(Object value) {
        if (value == null) return null;
        if (value instanceof LocalDateTime ldt) return ldt;
        if (value instanceof java.sql.Timestamp ts) return ts.toLocalDateTime();
        if (value instanceof java.time.OffsetDateTime odt) return odt.toLocalDateTime();
        if (value instanceof java.util.Date d) return new java.sql.Timestamp(d.getTime()).toLocalDateTime();
        return null;
    }

    private List<FishRoomRow> fallbackRooms() {
        return List.of(
                new FishRoomRow(1L, "FISH_R01", "Sảnh San Hô", 10L, 500L, "CHIP", "CORAL_A", "Sảnh San Hô", 1L, 1, 8, true, true, true, true, true, true, 20L, 50L, 80L, new BigDecimal("0.05")),
                new FishRoomRow(2L, "FISH_R02", "Vườn Tiền Thưởng", 20L, 1000L, "CHIP", "TREASURE_B", "Vườn Tiền Thưởng", 1L, 1, 10, true, true, true, true, true, true, 30L, 60L, 100L, new BigDecimal("0.055")),
                new FishRoomRow(3L, "FISH_R03", "Sảnh Phú Hào", 50L, 2500L, "CHIP", "WEALTH_C", "Sảnh Phú Hào", 5L, 1, 12, true, true, true, true, true, true, 50L, 120L, 180L, new BigDecimal("0.06"))
        );
    }

    private List<FishTargetRow> fallbackTargets() {
        return List.of(
                new FishTargetRow("FISH_GUPPY", "Cá lá xanh", "COMMON", "fish_guppy", 1, 1, 1, 15, 22, new BigDecimal("2"), new BigDecimal("2"), "FIXED", null, null, 150, 1, "Cá thường rất dễ hạ"),
                new FishTargetRow("FISH_CLOWN", "Cá hề", "COMMON", "fish_clown", 1, 2, 2, 18, 28, new BigDecimal("3"), new BigDecimal("3"), "FIXED", null, null, 145, 1, "Thưởng cơ bản 3x"),
                new FishTargetRow("FISH_PUFFER", "Cá nóc", "COMMON", "fish_puffer", 1, 4, 4, 28, 42, new BigDecimal("5"), new BigDecimal("5"), "FIXED", null, null, 135, 1, "Thưởng cơ bản 5x"),
                new FishTargetRow("GOLD_DRAGONFISH", "Cá tiên vàng", "GOLD", "gold_dragonfish", 2, 1, 11, 85, 120, new BigDecimal("20"), new BigDecimal("30"), "RANGE", null, null, 65, 3, "Cá vàng thưởng cao"),
                new FishTargetRow("SPECIAL_FORTUNE_TURTLE", "Rùa chiêu tài", "SPECIAL", "special_fortune_turtle", 4, 3, 33, 135, 220, new BigDecimal("40"), new BigDecimal("250"), "TIERED", null, null, 16, 8, "Rùa hiếm có bạo thưởng"),
                new FishTargetRow("BOSS_OCEAN_KRAKEN", "Bạch tuộc khổng lồ", "BOSS", "boss_ocean_kraken", 5, 3, 43, 280, 420, new BigDecimal("150"), new BigDecimal("260"), "RANGE", null, "LUCKY", 6, 18, "Boss cực hiếm"),
                new FishTargetRow("JACKPOT_RAINBOW_FISH", "Cá ngũ sắc", "JACKPOT", "jackpot_rainbow_fish", 8, 1, 51, 300, 450, new BigDecimal("66"), new BigDecimal("168"), "TIERED", null, "SPEED", 4, 20, "Cá jackpot hiếm")
        );
    }

    private List<FishSkillRow> fallbackSkills() {
        return List.of(
                new FishSkillRow("LOCK_TARGET", "Khóa mục tiêu", "TOGGLE", 0, 0L, 0, null, null, 1, true, "Bám theo cá đã khóa"),
                new FishSkillRow("AUTO_FIRE", "Tự động bắn", "TOGGLE", 0, 0L, 0, null, null, 1, true, "Tự bắn liên tục"),
                new FishSkillRow("FURY_MODE", "Ngư lôi", "ACTIVE", 40, 50L, 12000, new BigDecimal("2.5"), 6000, 3, true, "Ngắm điểm nổ và quét đàn cá gần mục tiêu"),
                new FishSkillRow("FREEZE_BOMB", "Đóng băng", "ACTIVE", 50, 80L, 18000, new BigDecimal("1.0"), 5000, 4, true, "Đóng băng toàn bộ cá trong phòng"),
                new FishSkillRow("LIGHTNING_NET", "Lôi ngư sét", "ACTIVE", 70, 100L, 25000, new BigDecimal("3.0"), 0, 5, true, "Phóng 10 lôi ngư sét cỡ lớn vào vùng ngắm"),
                new FishSkillRow("DRILL_BULLET", "Vực Xoáy Hải Vương", "ACTIVE", 20, 30L, 12000, new BigDecimal("2.6"), 4200, 2, true, "Thả xoáy nước vào điểm chỉ định, hút và nghiền nát đàn cá trong vùng ngắm")
        );
    }
}
