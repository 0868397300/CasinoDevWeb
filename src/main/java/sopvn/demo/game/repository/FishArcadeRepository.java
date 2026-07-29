package sopvn.demo.game.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.game.dto.GameRuleOddsConfig;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

@Repository
public class FishArcadeRepository {

    @PersistenceContext
    private EntityManager em;

    @PersistenceContext(unitName = "history")
    private EntityManager historyEm;

    private static final AtomicLong SYNTHETIC_FISH_BATCH_ID = new AtomicLong(-1L);

    public record FishRoomRow(
            Long roomId,
            String roomCode,
            String roomName,
            Long minBet,
            Long maxBet,
            Integer maxPlayers,
            String status,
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
            Long speedUnlockBet,
            Long megaUnlockBet,
            Long luckyUnlockBet,
            BigDecimal eventPointRate
    ) {}

    public List<FishRoomRow> listRooms(String gameCode) {
        try {
            List<Object[]> rows = em.createNativeQuery(
                            "SELECT r.id, r.room_code, r.name, r.min_bet, r.max_bet, r.max_players, r.status, r.mode, " +
                                    "fc.scene_code, fc.scene_name, fc.bet_step, fc.min_cannon_level, fc.max_cannon_level, " +
                                    "fc.auto_fire_enabled, fc.lock_target_enabled, fc.fury_mode_enabled, fc.freeze_skill_enabled, " +
                                    "fc.lightning_skill_enabled, fc.drill_bullet_enabled, fc.speed_jackpot_unlock_bet, " +
                                    "fc.mega_jackpot_unlock_bet, fc.lucky_jackpot_unlock_bet " +
                                    "FROM game.game_rooms r " +
                                    "JOIN game.games g ON g.id = r.game_id " +
                                    "LEFT JOIN game.fish_room_configs fc ON fc.room_id = r.id " +
                                    "WHERE g.code = ? AND UPPER(LTRIM(RTRIM(r.status))) = N'ACTIVE' " +
                                    "ORDER BY r.room_code ASC")
                    .setParameter(1, gameCode)
                    .getResultList();

            if (rows == null || rows.isEmpty()) {
                return fallbackRooms();
            }

            return rows.stream()
                    .map(r -> {
                        Long roomId = toLong(r[0], 1L);
                        String roomCode = str(r[1], "FISH_R01");
                        String roomName = str(r[2], roomCode);
                        Long minBet = toLong(r[3], 10L);
                        Long maxBet = toLong(r[4], 500L);
                        Integer maxPlayers = toInt(r[5], 50);
                        String status = str(r[6], "ACTIVE");
                        String mode = str(r[7], "CHIP");

                        Long betStep = toLong(r[10], defaultBetStep(minBet));
                        Integer minCannonLevel = Math.max(1, toInt(r[11], 1));
                        Integer maxCannonLevel = Math.max(minCannonLevel, toInt(r[12], 10));

                        return new FishRoomRow(
                                roomId,
                                roomCode,
                                roomName,
                                minBet,
                                maxBet,
                                maxPlayers,
                                status,
                                mode,
                                str(r[8], roomCode),
                                str(r[9], roomName),
                                Math.max(1L, betStep),
                                minCannonLevel,
                                maxCannonLevel,
                                toBoolean(r[13], true),
                                toBoolean(r[14], true),
                                toBoolean(r[15], true),
                                toBoolean(r[16], true),
                                toBoolean(r[17], true),
                                toBoolean(r[18], true),
                                toLong(r[19], Math.max(20L, minBet * 2)),
                                toLong(r[20], Math.max(60L, minBet * 6)),
                                toLong(r[21], Math.max(100L, minBet * 10)),
                                BigDecimal.ZERO
                        );
                    })
                    .toList();

        } catch (Exception ex) {
            return fallbackRooms();
        }
    }

    public List<FishTargetRow> listTargets(String gameCode) {
        return fallbackTargets();
    }

    public List<FishSkillRow> listSkills(String gameCode) {
        return fallbackSkills();
    }

    public List<FishJackpotTierRow> listJackpotTiers(String gameCode, Long roomId) {
        return List.of();
    }

    public List<FishJackpotTierRow> listJackpotTiers(String gameCode) {
        return List.of();
    }

    public FishJackpotTierRow findJackpotTier(String gameCode, Long roomId, String tierCode) {
        return null;
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public Long findLatestActiveSessionId(long userId, long gameId) {
        try {
            Object v = historyEm.createNativeQuery(
                            "SELECT TOP 1 id FROM game.game_sessions WHERE user_id=? AND game_id=? AND status=N'ACTIVE' ORDER BY started_at DESC, id DESC")
                    .setParameter(1, userId)
                    .setParameter(2, gameId)
                    .getSingleResult();
            return v == null ? null : ((Number) v).longValue();
        } catch (NoResultException ex) {
            try {
                Object id = historyEm.createNativeQuery(
                                "INSERT INTO game.game_sessions(user_id, game_id, mode, status, started_at) OUTPUT INSERTED.id VALUES(?,?,N'CHIP',N'ACTIVE',SYSUTCDATETIME())")
                        .setParameter(1, userId)
                        .setParameter(2, gameId)
                        .getSingleResult();
                return ((Number) id).longValue();
            } catch (Exception ignored) {
                return null;
            }
        } catch (Exception ex) {
            return null;
        }
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public long findOrCreateOpenRound(long gameId, long roomId) {
        return findOrCreateOpenRound(gameId, roomId, null);
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public long findOrCreateOpenRound(long gameId, long roomId, GameRuleOddsConfig config) {
        try {
            Object v = historyEm.createNativeQuery(
                            "SELECT TOP 1 id FROM game.game_rounds WHERE game_id=? AND room_id=? AND status IN (N'OPEN',N'BETTING') ORDER BY id DESC")
                    .setParameter(1, gameId)
                    .setParameter(2, roomId)
                    .getSingleResult();
            return v == null ? 0L : ((Number) v).longValue();
        } catch (NoResultException ignored) {
            Object nextObj = historyEm.createNativeQuery(
                            "SELECT ISNULL(MAX(round_no),0)+1 FROM game.game_rounds WITH (UPDLOCK, HOLDLOCK) WHERE game_id=? AND room_id=?")
                    .setParameter(1, gameId)
                    .setParameter(2, roomId)
                    .getSingleResult();
            long nextNo = nextObj == null ? 1L : ((Number) nextObj).longValue();
            Object idObj = historyEm.createNativeQuery(
                            """
                            INSERT INTO game.game_rounds
                            (game_id, room_id, round_no, status, opened_at, outcome_json,
                             binding_id, ruleset_id, odds_profile_id, rule_snapshot_json, odds_snapshot_json, config_applied_at)
                            OUTPUT INSERTED.id
                            VALUES (?, ?, ?, N'OPEN', SYSUTCDATETIME(), N'{"game":"FISH"}', ?, ?, ?, ?, ?, SYSUTCDATETIME())
                            """)
                    .setParameter(1, gameId)
                    .setParameter(2, roomId)
                    .setParameter(3, nextNo)
                    .setParameter(4, config == null ? null : config.bindingId())
                    .setParameter(5, config == null ? null : config.ruleSetId())
                    .setParameter(6, config == null ? null : config.oddsProfileId())
                    .setParameter(7, config == null ? null : config.ruleConfigJson())
                    .setParameter(8, config == null ? null : config.oddsParamsJson())
                    .getSingleResult();
            return ((Number) idObj).longValue();
        } catch (Exception ex) {
            ex.printStackTrace();
            return 0L;
        }
    }

    @Transactional(transactionManager = "historyTransactionManager", readOnly = true)
    public long findRoundNo(long roundId) {
        try {
            Object v = historyEm.createNativeQuery("SELECT round_no FROM game.game_rounds WHERE id=?")
                    .setParameter(1, roundId)
                    .getSingleResult();
            return v == null ? 0L : ((Number) v).longValue();
        } catch (Exception ex) {
            return 0L;
        }
    }

    public void ensureSessionStats(long sessionId,
                                   long gameId,
                                   long roomId,
                                   long userId,
                                   LocalDateTime startedAt) {
    }

    public void initSessionStatsIfMissing(long sessionId,
                                          long gameId,
                                          long roomId,
                                          long userId,
                                          LocalDateTime startedAt) {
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
        try {
            long roundId = findOrCreateOpenRound(gameId, roomId);
            if (roundId <= 0L) return SYNTHETIC_FISH_BATCH_ID.getAndDecrement();
            Object idObj = historyEm.createNativeQuery(
                            "INSERT INTO game.bets(round_id, user_id, total_stake, status, placed_at, client_request_id) OUTPUT INSERTED.id VALUES (?,?,?,N'PLACED',SYSUTCDATETIME(),?)")
                    .setParameter(1, roundId)
                    .setParameter(2, userId)
                    .setParameter(3, totalStake)
                    .setParameter(4, "FISH_FIRE_" + userId + "_" + UUID.randomUUID())
                    .getSingleResult();
            return ((Number) idObj).longValue();
        } catch (Exception ex) {
            ex.printStackTrace();
            return SYNTHETIC_FISH_BATCH_ID.getAndDecrement();
        }
    }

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
        return createFireBatch(
                sessionId,
                gameId,
                roomId,
                userId,
                fireMode,
                cannonLevel,
                bulletCount,
                totalStake,
                resultJson
        );
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public void settleFireBatch(long fireBatchId,
                                int hitCount,
                                long totalPayout,
                                String resultJson) {
        if (fireBatchId <= 0L) return;
        try {
            Object stakeObj = historyEm.createNativeQuery("SELECT total_stake FROM game.bets WHERE id=?")
                    .setParameter(1, fireBatchId)
                    .getSingleResult();
            long stake = stakeObj == null ? 0L : ((Number) stakeObj).longValue();
            historyEm.createNativeQuery(
                            "INSERT INTO game.bet_items(bet_id, bet_type_code, selection_code, stake, odds, payout, result_status) VALUES(?,N'FISH_FIRE',?, ?, 1.000000, ?, ?)")
                    .setParameter(1, fireBatchId)
                    .setParameter(2, hitCount > 0 ? "HIT" : "MISS")
                    .setParameter(3, stake)
                    .setParameter(4, totalPayout)
                    .setParameter(5, totalPayout > 0 ? "WIN" : "LOSE")
                    .executeUpdate();
            historyEm.createNativeQuery("UPDATE game.bets SET status=N'SETTLED', settled_at=SYSUTCDATETIME() WHERE id=?")
                    .setParameter(1, fireBatchId)
                    .executeUpdate();
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    public void settleFireBatch(long fireBatchId,
                                int hitCount,
                                long totalPayout,
                                LocalDateTime endedAt,
                                LocalDateTime settledAt,
                                String resultJson) {
        settleFireBatch(fireBatchId, hitCount, totalPayout, resultJson);
    }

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
    }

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
        try {
            long roundId = findOrCreateOpenRound(gameId, roomId);
            if (roundId <= 0L) return;
            Object betIdObj = historyEm.createNativeQuery(
                            "INSERT INTO game.bets(round_id, user_id, total_stake, status, placed_at, settled_at, client_request_id) OUTPUT INSERTED.id VALUES (?,?,?,N'SETTLED',SYSUTCDATETIME(),SYSUTCDATETIME(),?)")
                    .setParameter(1, roundId)
                    .setParameter(2, userId)
                    .setParameter(3, chipCost)
                    .setParameter(4, "FISH_SKILL_" + userId + "_" + UUID.randomUUID())
                    .getSingleResult();
            long betId = ((Number) betIdObj).longValue();
            historyEm.createNativeQuery(
                            "INSERT INTO game.bet_items(bet_id, bet_type_code, selection_code, stake, odds, payout, result_status) VALUES(?,N'FISH_SKILL',?, ?, 1.000000, ?, ?)")
                    .setParameter(1, betId)
                    .setParameter(2, skillCode == null ? "SKILL" : skillCode)
                    .setParameter(3, chipCost)
                    .setParameter(4, effectPayout)
                    .setParameter(5, effectPayout > 0 ? "WIN" : "LOSE")
                    .executeUpdate();
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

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

    public List<Map<String, Object>> findRecentKillFeed(long roomId, int limit) {
        return List.of();
    }

    public void updateSessionStats(long sessionId,
                                   long bulletsDelta,
                                   long stakeDelta,
                                   long basePayoutDelta,
                                   long jackpotPayoutDelta,
                                   long killsDelta,
                                   long bossKillsDelta,
                                   long skillUsesDelta,
                                   long eventPointsDelta) {
    }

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
    }

    public void addJackpotContribution(long tierId, long amount) {
    }

    public void resetJackpotAfterWin(long tierId, long resetBalance) {
    }

    public void incrementJackpotTier(long gameId, String tierCode, long contribution) {
    }

    public void payoutJackpot(long gameId, String tierCode, long winAmount, long resetAmount) {
    }

    public void addEventPoints(long userId,
                               long gameId,
                               int amount,
                               String refType,
                               Long refId,
                               String note) {
    }

    public List<FishRoomConfigRow> listRoomConfigs(String gameCode) {
        return listRooms(gameCode)
                .stream()
                .map(row -> new FishRoomConfigRow(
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
                ))
                .toList();
    }

    public long getUserItemQuantity(long userId, String itemCode) {
        return 0L;
    }

    public void addUserItemQuantity(long userId,
                                    String itemCode,
                                    String itemName,
                                    String itemType,
                                    long quantity,
                                    String sourceType) {
    }


    private static boolean toBoolean(Object value, boolean fallback) {
        if (value == null) return fallback;
        if (value instanceof Boolean b) return b;
        if (value instanceof Number n) return n.intValue() != 0;
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) return fallback;
        return "1".equals(text) || "true".equalsIgnoreCase(text) || "yes".equalsIgnoreCase(text);
    }

    private static Long defaultBetStep(Long minBet) {
        if (minBet == null || minBet <= 10L) return 1L;
        if (minBet <= 50L) return 5L;
        if (minBet <= 100L) return 10L;
        if (minBet <= 500L) return 50L;
        return 100L;
    }

    private static String str(Object value, String fallback) {
        if (value == null) return fallback;
        String s = String.valueOf(value);
        return s.isBlank() ? fallback : s;
    }

    private static Long toLong(Object value, Long fallback) {
        if (value == null) return fallback;
        if (value instanceof Number n) return n.longValue();
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (Exception ex) {
            return fallback;
        }
    }

    private static Integer toInt(Object value, Integer fallback) {
        if (value == null) return fallback;
        if (value instanceof Number n) return n.intValue();
        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (Exception ex) {
            return fallback;
        }
    }
    
    private List<FishRoomRow> fallbackRooms() {
        return List.of(
        		new FishRoomRow(
        		        1L,
        		        "FISH_R01",
        		        "Coral Lobby",
        		        10L,
        		        500L,
        		        50,
        		        "ACTIVE",
        		        "CHIP",
        		        "CORAL_A",
        		        "Coral Lobby",
        		        1L,
        		        1,
        		        8,
        		        true,
        		        true,
        		        true,
        		        true,
        		        true,
        		        true,
        		        20L,
        		        50L,
        		        80L,
        		        BigDecimal.ZERO
        		),
        		new FishRoomRow(
        		        2L,
        		        "FISH_R02",
        		        "Bonus Garden",
        		        20L,
        		        1000L,
        		        80,
        		        "ACTIVE",
        		        "CHIP",
        		        "TREASURE_B",
        		        "Bonus Garden",
        		        1L,
        		        1,
        		        10,
        		        true,
        		        true,
        		        false,
        		        false,
        		        false,
        		        false,
        		        30L,
        		        60L,
        		        100L,
        		        BigDecimal.ZERO
        		),
        		new FishRoomRow(
        		        3L,
        		        "FISH_R03",
        		        "Wealth Lobby",
        		        50L,
        		        2500L,
        		        100,
        		        "ACTIVE",
        		        "CHIP",
        		        "WEALTH_C",
        		        "Wealth Lobby",
        		        5L,
        		        1,
        		        12,
        		        true,
        		        true,
        		        false,
        		        false,
        		        false,
        		        false,
        		        50L,
        		        120L,
        		        180L,
        		        BigDecimal.ZERO
        		)
        );
    }

    private List<FishTargetRow> fallbackTargets() {
        return List.of(
                new FishTargetRow(
                        "FISH_GUPPY",
                        "Green Leaf Fish",
                        "COMMON",
                        "fish_guppy",
                        1,
                        1,
                        1,
                        15,
                        22,
                        new BigDecimal("2"),
                        new BigDecimal("2"),
                        "FIXED",
                        null,
                        null,
                        150,
                        0,
                        "A common fish that is very easy to defeat"
                ),
                new FishTargetRow(
                        "FISH_CLOWN",
                        "Clownfish",
                        "COMMON",
                        "fish_clown",
                        1,
                        2,
                        2,
                        18,
                        28,
                        new BigDecimal("3"),
                        new BigDecimal("3"),
                        "FIXED",
                        null,
                        null,
                        145,
                        0,
                        "Base reward 3x"
                ),
                new FishTargetRow(
                        "FISH_PUFFER",
                        "Pufferfish",
                        "COMMON",
                        "fish_puffer",
                        1,
                        4,
                        4,
                        28,
                        42,
                        new BigDecimal("5"),
                        new BigDecimal("5"),
                        "FIXED",
                        null,
                        null,
                        135,
                        0,
                        "Base reward 5x"
                ),
                new FishTargetRow(
                        "GOLD_DRAGONFISH",
                        "Golden Angelfish",
                        "GOLD",
                        "gold_dragonfish",
                        2,
                        1,
                        11,
                        85,
                        120,
                        new BigDecimal("20"),
                        new BigDecimal("30"),
                        "RANGE",
                        null,
                        null,
                        65,
                        0,
                        "High-reward golden fish"
                ),
                new FishTargetRow(
                        "SPECIAL_FORTUNE_TURTLE",
                        "Fortune Turtle",
                        "SPECIAL",
                        "special_fortune_turtle",
                        4,
                        3,
                        33,
                        135,
                        220,
                        new BigDecimal("40"),
                        new BigDecimal("250"),
                        "TIERED",
                        null,
                        null,
                        16,
                        0,
                        "A rare turtle with huge rewards"
                ),
                new FishTargetRow(
                        "BOSS_OCEAN_KRAKEN",
                        "Giant Octopus",
                        "BOSS",
                        "boss_ocean_kraken",
                        5,
                        3,
                        43,
                        280,
                        420,
                        new BigDecimal("150"),
                        new BigDecimal("260"),
                        "RANGE",
                        null,
                        null,
                        6,
                        0,
                        "Extremely rare boss"
                ),
                new FishTargetRow(
                        "JACKPOT_RAINBOW_FISH",
                        "Rainbow Fish",
                        "JACKPOT",
                        "jackpot_rainbow_fish",
                        8,
                        1,
                        51,
                        300,
                        450,
                        new BigDecimal("66"),
                        new BigDecimal("168"),
                        "TIERED",
                        null,
                        null,
                        4,
                        0,
                        "Rare jackpot fish"
                )
        );
    }

    private List<FishSkillRow> fallbackSkills() {
        return List.of(
                new FishSkillRow(
                        "LOCK_TARGET",
                        "Lock Target",
                        "TOGGLE",
                        0,
                        0L,
                        0,
                        BigDecimal.ZERO,
                        0,
                        1,
                        true,
                        "Locks a target so bullets prioritize the selected fish."
                ),
                new FishSkillRow(
                        "AUTO_FIRE",
                        "Auto Fire",
                        "TOGGLE",
                        0,
                        0L,
                        0,
                        BigDecimal.ZERO,
                        0,
                        1,
                        true,
                        "Continuously fires automatically using the current bullet level."
                ),
                new FishSkillRow(
                        "FURY_MODE",
                        "Torpedo",
                        "ACTIVE",
                        0,
                        0L,
                        12000,
                        new BigDecimal("4.00"),
                        0,
                        1,
                        true,
                        "Launches a torpedo that sweeps through multiple high-value fish on the screen."
                ),
                new FishSkillRow(
                        "FREEZE_BOMB",
                        "Freeze",
                        "ACTIVE",
                        0,
                        0L,
                        15000,
                        new BigDecimal("1.00"),
                        5000,
                        1,
                        true,
                        "Freezes all fish in the room for 5 seconds."
                ),
                new FishSkillRow(
                        "LIGHTNING_NET",
                        "Lightning Torpedo",
                        "ENERGY",
                        100,
                        0L,
                        8000,
                        new BigDecimal("10.00"),
                        3500,
                        1,
                        true,
                        "Use when energy is full to release lightning and defeat multiple fish within the targeted area."
                ),
                new FishSkillRow(
                        "DRILL_BULLET",
                        "Whirlpool",
                        "ACTIVE",
                        0,
                        0L,
                        25000,
                        new BigDecimal("5.00"),
                        0,
                        1,
                        true,
                        "Creates a whirlpool that pulls in and defeats multiple fish around the selected point."
                )
        );
    }
}