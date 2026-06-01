package sopvn.demo.game.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

@Repository
public class FishArcadeRepository {

    @PersistenceContext
    private EntityManager em;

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
                            "SELECT r.id, r.room_code, r.name, r.min_bet, r.max_bet, r.max_players, r.status, r.mode " +
                                    "FROM game.game_rooms r " +
                                    "JOIN game.games g ON g.id = r.game_id " +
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

                        return new FishRoomRow(
                                roomId,
                                roomCode,
                                roomName,
                                minBet,
                                maxBet,
                                maxPlayers,
                                status,
                                mode,
                                roomCode,
                                roomName,
                                defaultBetStep(minBet),
                                1,
                                10,
                                true,
                                true,
                                true,
                                true,
                                true,
                                true,
                                Math.max(20L, minBet * 2),
                                Math.max(60L, minBet * 6),
                                Math.max(100L, minBet * 10),
                                BigDecimal.ZERO
                        );
                    })
                    .toList();

        } catch (Exception ex) {
            return fallbackRooms();
        }
    }


    @Transactional
    public void enterRoom(long roomId, long userId, int maxPlayers) {
        if (roomId <= 0 || userId <= 0) {
            return;
        }

        Object alreadyObj = em.createNativeQuery(
                        "SELECT COUNT(1) FROM game.room_members WHERE room_id=? AND user_id=? AND left_at IS NULL")
                .setParameter(1, roomId)
                .setParameter(2, userId)
                .getSingleResult();
        boolean alreadyInRoom = alreadyObj != null && ((Number) alreadyObj).longValue() > 0L;

        if (!alreadyInRoom && maxPlayers > 0) {
            int activeCount = countActiveRoomMembers(roomId);
            if (activeCount >= maxPlayers) {
                throw new IllegalStateException("Phòng đã đủ người.");
            }
        }

        em.createNativeQuery(
                        "UPDATE rm SET left_at=SYSUTCDATETIME() " +
                                "FROM game.room_members rm " +
                                "JOIN game.game_rooms current_room ON current_room.id=? " +
                                "JOIN game.game_rooms old_room ON old_room.id=rm.room_id " +
                                "WHERE rm.user_id=? AND rm.left_at IS NULL " +
                                "AND old_room.game_id=current_room.game_id AND rm.room_id<>?")
                .setParameter(1, roomId)
                .setParameter(2, userId)
                .setParameter(3, roomId)
                .executeUpdate();

        if (alreadyInRoom) {
            return;
        }

        Object seatObj = em.createNativeQuery(
                        "SELECT ISNULL(MAX(seat_no), 0) + 1 FROM game.room_members WHERE room_id=? AND left_at IS NULL")
                .setParameter(1, roomId)
                .getSingleResult();
        int seatNo = seatObj == null ? 1 : ((Number) seatObj).intValue();

        em.createNativeQuery(
                        "INSERT INTO game.room_members(room_id, user_id, seat_no, joined_at, left_at) " +
                                "VALUES (?, ?, ?, SYSUTCDATETIME(), NULL)")
                .setParameter(1, roomId)
                .setParameter(2, userId)
                .setParameter(3, seatNo)
                .executeUpdate();
    }

    @Transactional
    public void leaveRoom(long roomId, long userId) {
        if (roomId <= 0 || userId <= 0) {
            return;
        }
        em.createNativeQuery(
                        "UPDATE game.room_members SET left_at=SYSUTCDATETIME() " +
                                "WHERE room_id=? AND user_id=? AND left_at IS NULL")
                .setParameter(1, roomId)
                .setParameter(2, userId)
                .executeUpdate();
    }

    @Transactional(readOnly = true)
    public int countActiveRoomMembers(long roomId) {
        if (roomId <= 0) {
            return 0;
        }
        Object v = em.createNativeQuery(
                        "SELECT COUNT(DISTINCT user_id) FROM game.room_members WHERE room_id=? AND left_at IS NULL")
                .setParameter(1, roomId)
                .getSingleResult();
        return v == null ? 0 : ((Number) v).intValue();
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

    public Long findLatestActiveSessionId(long userId, long gameId) {
        return null;
    }

    public long findOrCreateOpenRound(long gameId, long roomId) {
        return 0L;
    }

    public long findRoundNo(long roundId) {
        return 0L;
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

    public long createFireBatch(long sessionId,
                                long gameId,
                                long roomId,
                                long userId,
                                String fireMode,
                                int cannonLevel,
                                int bulletCount,
                                long totalStake,
                                String resultJson) {
        return SYNTHETIC_FISH_BATCH_ID.getAndDecrement();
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

    public void settleFireBatch(long fireBatchId,
                                int hitCount,
                                long totalPayout,
                                String resultJson) {
    }

    public void settleFireBatch(long fireBatchId,
                                int hitCount,
                                long totalPayout,
                                LocalDateTime endedAt,
                                LocalDateTime settledAt,
                                String resultJson) {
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
        		        "Sảnh San Hô",
        		        10L,
        		        500L,
        		        50,
        		        "ACTIVE",
        		        "CHIP",
        		        "CORAL_A",
        		        "Sảnh San Hô",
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
        		        "Vườn Tiền Thưởng",
        		        20L,
        		        1000L,
        		        80,
        		        "ACTIVE",
        		        "CHIP",
        		        "TREASURE_B",
        		        "Vườn Tiền Thưởng",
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
        		        "Sảnh Phú Hào",
        		        50L,
        		        2500L,
        		        100,
        		        "ACTIVE",
        		        "CHIP",
        		        "WEALTH_C",
        		        "Sảnh Phú Hào",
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
                        "Cá lá xanh",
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
                        "Cá thường rất dễ hạ"
                ),
                new FishTargetRow(
                        "FISH_CLOWN",
                        "Cá hề",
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
                        "Thưởng cơ bản 3x"
                ),
                new FishTargetRow(
                        "FISH_PUFFER",
                        "Cá nóc",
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
                        "Thưởng cơ bản 5x"
                ),
                new FishTargetRow(
                        "GOLD_DRAGONFISH",
                        "Cá tiên vàng",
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
                        "Cá vàng thưởng cao"
                ),
                new FishTargetRow(
                        "SPECIAL_FORTUNE_TURTLE",
                        "Rùa chiêu tài",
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
                        "Rùa hiếm có bạo thưởng"
                ),
                new FishTargetRow(
                        "BOSS_OCEAN_KRAKEN",
                        "Bạch tuộc khổng lồ",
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
                        "Boss cực hiếm"
                ),
                new FishTargetRow(
                        "JACKPOT_RAINBOW_FISH",
                        "Cá ngũ sắc",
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
                        "Cá jackpot hiếm"
                )
        );
    }

    private List<FishSkillRow> fallbackSkills() {
        return List.of(
                new FishSkillRow(
                        "LOCK_TARGET",
                        "Khóa mục tiêu",
                        "TOGGLE",
                        0,
                        0L,
                        0,
                        BigDecimal.ZERO,
                        0,
                        1,
                        true,
                        "Khóa mục tiêu để đạn ưu tiên bắn cá đã chọn."
                ),
                new FishSkillRow(
                        "AUTO_FIRE",
                        "Tự động bắn",
                        "TOGGLE",
                        0,
                        0L,
                        0,
                        BigDecimal.ZERO,
                        0,
                        1,
                        true,
                        "Tự động bắn liên tục theo mức đạn hiện tại."
                ),
                new FishSkillRow(
                        "FURY_MODE",
                        "Ngư lôi",
                        "ACTIVE",
                        0,
                        0L,
                        12000,
                        new BigDecimal("4.00"),
                        0,
                        1,
                        true,
                        "Ngư lôi quét nhiều cá có giá trị cao trong màn."
                ),
                new FishSkillRow(
                        "FREEZE_BOMB",
                        "Đóng băng",
                        "ACTIVE",
                        0,
                        0L,
                        15000,
                        new BigDecimal("1.00"),
                        5000,
                        1,
                        true,
                        "Đóng băng toàn bộ cá trong phòng trong 5 giây."
                ),
                new FishSkillRow(
                        "LIGHTNING_NET",
                        "Lôi ngư sét",
                        "ENERGY",
                        100,
                        0L,
                        8000,
                        new BigDecimal("10.00"),
                        3500,
                        1,
                        true,
                        "Dùng khi đầy năng lượng, phóng sét hạ nhiều cá trong vùng ngắm."
                ),
                new FishSkillRow(
                        "DRILL_BULLET",
                        "Vực xoáy",
                        "ACTIVE",
                        0,
                        0L,
                        25000,
                        new BigDecimal("5.00"),
                        0,
                        1,
                        true,
                        "Tạo vùng xoáy hút và hạ nhiều cá quanh điểm bấm."
                )
        );
    }
}