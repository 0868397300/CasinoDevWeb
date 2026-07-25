package sopvn.demo.promo.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.core.service.WalletService;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Nhiệm vụ thực tế dùng chung cho Website và Flutter.
 *
 * Cấu hình được lưu trong promo.missions.target_json để không phải tạo thêm
 * nhiều bảng con. Tiến độ từng chu kỳ được lưu trong promo.mission_progress.
 */
@Service
public class MissionRewardService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final String HISTORY_DB = "CasinoSimPlatform_History";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final JdbcTemplate jdbcTemplate;
    private final WalletService walletService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public MissionRewardService(JdbcTemplate jdbcTemplate, WalletService walletService) {
        this.jdbcTemplate = jdbcTemplate;
        this.walletService = walletService;
    }

    @Transactional
    public MissionCenterVm getMissionCenter(long userId) {
        List<MissionConfig> configs = loadActiveConfigs();
        List<MissionCardVm> cards = new ArrayList<>();

        for (MissionConfig config : configs) {
            if ("LEADERBOARD_RANK".equals(config.type)) {
                continue;
            }
            cards.add(syncOne(userId, config));
        }

        long completed = cards.stream().filter(c -> "COMPLETED".equals(c.status)).count();
        long claimed = cards.stream().filter(c -> "CLAIMED".equals(c.status)).count();
        long inProgress = Math.max(0, cards.size() - completed - claimed);
        long claimable = cards.stream().filter(MissionCardVm::claimable).count();

        return new MissionCenterVm(
                cards.size(),
                cards.stream().filter(c -> "DAILY".equals(c.period)).count(),
                cards.stream().filter(c -> "WEEKLY".equals(c.period)).count(),
                cards.stream().filter(c -> "MONTHLY".equals(c.period)).count(),
                completed,
                inProgress,
                claimed,
                claimable,
                cards
        );
    }

    @Transactional
    public MissionClaimResult claim(long userId, long progressId) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
                SELECT TOP 1
                       mp.id AS progress_id,
                       mp.user_id,
                       mp.status,
                       mp.reward_amount,
                       mp.period_key,
                       m.id AS mission_id,
                       m.code,
                       m.name,
                       m.target_json,
                       m.reward_chip,
                       m.is_active
                FROM promo.mission_progress mp WITH (UPDLOCK, ROWLOCK)
                INNER JOIN promo.missions m ON m.id = mp.mission_id
                WHERE mp.id = ? AND mp.user_id = ?
                """, progressId, userId);

        if (rows.isEmpty()) {
            throw new IllegalArgumentException("Không tìm thấy nhiệm vụ của tài khoản.");
        }

        Map<String, Object> row = rows.get(0);
        JsonNode json = readJson(text(row.get("target_json")));
        String targetType = upper(readText(json, "type", ""));
        if ("LEADERBOARD_RANK".equals(targetType)) {
            throw new IllegalArgumentException("Phần thưởng bảng xếp hạng phải nhận tại tab Thưởng BXH.");
        }
        String configuredRewardType = upper(readText(json, "rewardType", "FIXED_CHIP"));
        String status = text(row.get("status"));
        if ("CLAIMED".equalsIgnoreCase(status)) {
            long oldAmount = number(row.get("reward_amount"));
            return new MissionClaimResult(true, true, oldAmount, configuredRewardType,
                    "Phần thưởng nhiệm vụ này đã được nhận trước đó.");
        }
        if (!"COMPLETED".equalsIgnoreCase(status)) {
            throw new IllegalArgumentException("Nhiệm vụ chưa hoàn thành nên chưa thể nhận thưởng.");
        }
        if (!bool(row.get("is_active"))) {
            throw new IllegalArgumentException("Nhiệm vụ đã bị tạm dừng.");
        }

        // Không tin tuyệt đối trạng thái đã lưu từ lần mở trang trước. Trước khi cộng
        // thưởng phải đối soát lại dữ liệu nạp/cược/đăng nhập hiện tại để tránh nhận
        // thưởng từ một progress cũ từng bị đánh dấu COMPLETED sai.
        long missionId = number(row.get("mission_id"));
        MissionConfig liveConfig = loadActiveConfigs().stream()
                .filter(item -> item.id() == missionId)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Nhiệm vụ đã bị tạm dừng hoặc không còn tồn tại."));
        MissionCardVm liveProgress = syncOne(userId, liveConfig);
        if (liveProgress.progressId() != progressId || !liveProgress.claimable()) {
            throw new IllegalArgumentException("Nhiệm vụ chưa hoàn thành nên chưa thể nhận thưởng.");
        }

        String rewardType = configuredRewardType;
        long rewardAmount;

        if ("LUCKY_SPIN".equals(rewardType)) {
            long min = Math.max(1, readLong(json, "rewardMinChip", number(row.get("reward_chip"))));
            long max = Math.max(min, readLong(json, "rewardMaxChip", min));
            rewardAmount = randomInclusive(min, max);
        } else {
            rewardType = "FIXED_CHIP";
            rewardAmount = Math.max(1, readLong(json, "rewardChip", number(row.get("reward_chip"))));
        }

        long walletId = walletService.ensureWallet(userId);
        walletService.credit(
                walletId,
                "BONUS",
                rewardAmount,
                "MISSION_REWARD",
                progressId,
                "MISSION_REWARD_" + progressId
        );

        int updated = jdbcTemplate.update("""
                UPDATE promo.mission_progress
                SET status = N'CLAIMED',
                    reward_amount = ?,
                    claimed_at = SYSUTCDATETIME(),
                    updated_at = SYSUTCDATETIME(),
                    progress_json = JSON_MODIFY(
                        JSON_MODIFY(progress_json, '$.rewardAmount', ?),
                        '$.claimedAt', CONVERT(nvarchar(33), SYSUTCDATETIME(), 126)
                    )
                WHERE id = ? AND user_id = ? AND status = N'COMPLETED'
                """, rewardAmount, rewardAmount, progressId, userId);

        if (updated == 0) {
            // WalletService dùng idempotency key nên lời gọi lặp không thể cộng trùng.
            Long saved = jdbcTemplate.queryForObject(
                    "SELECT reward_amount FROM promo.mission_progress WHERE id = ? AND user_id = ?",
                    Long.class,
                    progressId,
                    userId
            );
            rewardAmount = saved == null ? rewardAmount : saved;
        }

        String message = "LUCKY_SPIN".equals(rewardType)
                ? "Vòng quay may mắn đã trúng " + fmt(rewardAmount) + " CHIP."
                : "Đã nhận " + fmt(rewardAmount) + " CHIP từ nhiệm vụ.";
        return new MissionClaimResult(true, false, rewardAmount, rewardType, message);
    }

    private MissionCardVm syncOne(long userId, MissionConfig config) {
        PeriodWindow window = currentWindow(config.period);
        long progressId = ensureProgress(userId, config.id, window.key);

        long depositCurrent = 0;
        long wagerCurrent = 0;
        long metricCurrent = 0;
        long metricTarget = 0;

        switch (config.type) {
            case "DEPOSIT_WAGER", "GAME_DEPOSIT_WAGER" -> {
                depositCurrent = sumDeposit(userId, window);
                wagerCurrent = "GAME_DEPOSIT_WAGER".equals(config.type) && config.gameId <= 0
                        ? 0
                        : sumWager(userId, config.gameId, window.startUtc, window.endUtc);
            }
            case "BET_AMOUNT" -> {
                wagerCurrent = sumWager(userId, config.gameId, window.startUtc, window.endUtc);
                metricCurrent = wagerCurrent;
                metricTarget = config.legacyTarget;
            }
            case "BET_COUNT" -> {
                metricCurrent = countBets(userId, config.gameId, window.startUtc, window.endUtc);
                metricTarget = config.legacyTarget;
            }
            case "WIN_COUNT" -> {
                metricCurrent = countWins(userId, config.gameId, window.startUtc, window.endUtc);
                metricTarget = config.legacyTarget;
            }
            case "LOGIN", "LOGIN_COUNT" -> {
                metricCurrent = countLogins(userId, window.startUtc, window.endUtc);
                metricTarget = Math.max(1, config.legacyTarget);
            }
            default -> {
                wagerCurrent = sumWager(userId, config.gameId, window.startUtc, window.endUtc);
                metricCurrent = wagerCurrent;
                metricTarget = config.legacyTarget;
            }
        }

        boolean completed;
        int percent;
        String progressText;

        if ("DEPOSIT_WAGER".equals(config.type) || "GAME_DEPOSIT_WAGER".equals(config.type)) {
            boolean depositOk = config.depositTarget <= 0 || depositCurrent >= config.depositTarget;
            boolean wagerOk = config.wagerTarget <= 0 || wagerCurrent >= config.wagerTarget;
            completed = depositOk && wagerOk;
            percent = combinedPercent(depositCurrent, config.depositTarget, wagerCurrent, config.wagerTarget);
            progressText = "Nạp " + fmt(depositCurrent)
                    + "/" + fmt(config.depositTarget) + " • Cược "
                    + fmt(wagerCurrent) + "/" + fmt(config.wagerTarget);
        } else {
            completed = metricTarget > 0 && metricCurrent >= metricTarget;
            percent = ratioPercent(metricCurrent, metricTarget);
            String suffix = metricSuffix(config.type);
            progressText = fmt(metricCurrent) + " / " + fmt(metricTarget)
                    + (suffix.isBlank() ? "" : " " + suffix);
        }

        Map<String, Object> existing = loadProgress(progressId);
        String existingStatus = text(existing.get("status"));
        String status = "CLAIMED".equalsIgnoreCase(existingStatus)
                ? "CLAIMED"
                : completed ? "COMPLETED" : "IN_PROGRESS";

        String progressJson = buildProgressJson(config, window, depositCurrent, wagerCurrent,
                metricCurrent, metricTarget, percent);

        jdbcTemplate.update("""
                UPDATE promo.mission_progress
                SET progress_json = ?,
                    status = ?,
                    completed_at = CASE
                        WHEN ? = N'COMPLETED' AND completed_at IS NULL THEN SYSUTCDATETIME()
                        ELSE completed_at
                    END,
                    updated_at = SYSUTCDATETIME()
                WHERE id = ?
                """, progressJson, status, status, progressId);

        long rewardAmount = number(existing.get("reward_amount"));
        LocalDateTime updatedAt = LocalDateTime.now(ZoneOffset.UTC);

        String rewardText = "LUCKY_SPIN".equals(config.rewardType)
                ? "Vòng quay " + fmt(config.rewardMin) + " - " + fmt(config.rewardMax) + " CHIP"
                : fmt(config.rewardChip) + " CHIP";

        String targetLabel = config.description;
        if (targetLabel == null || targetLabel.isBlank()) {
            if ("GAME_DEPOSIT_WAGER".equals(config.type)) {
                targetLabel = "Nạp " + fmt(config.depositTarget) + " VND và cược "
                        + fmt(config.wagerTarget) + " CHIP tại " + config.gameName + ".";
            } else if ("DEPOSIT_WAGER".equals(config.type)) {
                targetLabel = "Nạp " + fmt(config.depositTarget) + " VND và cược "
                        + fmt(config.wagerTarget) + " CHIP.";
            } else {
                targetLabel = progressText;
            }
        }

        int depositPercent = config.depositTarget <= 0
                ? 0
                : ratioPercent(depositCurrent, config.depositTarget);
        int wagerPercent = config.wagerTarget <= 0
                ? 0
                : ratioPercent(wagerCurrent, config.wagerTarget);

        return new MissionCardVm(
                config.id,
                progressId,
                config.code,
                config.name,
                config.thumbnailUrl,
                config.bannerUrl,
                config.period,
                periodLabel(config.period),
                config.type,
                config.gameCode,
                config.gameName,
                targetLabel,
                config.description,
                config.depositTarget,
                depositCurrent,
                depositPercent,
                config.wagerTarget,
                wagerCurrent,
                wagerPercent,
                config.legacyTarget,
                metricCurrent,
                percent,
                progressText,
                metricLabel(config.type),
                metricSuffix(config.type),
                status,
                statusLabel(status),
                statusClass(status),
                config.rewardType,
                config.rewardChip,
                config.rewardMin,
                config.rewardMax,
                rewardAmount,
                rewardText,
                "COMPLETED".equals(status),
                window.key,
                updatedAt
        );
    }

    private List<MissionConfig> loadActiveConfigs() {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
                SELECT m.id, m.code, m.name, m.thumbnail_url, m.banner_url,
                       m.period, m.target_json, m.reward_chip,
                       JSON_VALUE(m.target_json, '$.gameCode') AS game_code,
                       g.id AS game_id,
                       g.name AS game_name
                FROM promo.missions m
                LEFT JOIN game.games g
                  ON g.code = JSON_VALUE(m.target_json, '$.gameCode')
                WHERE m.is_active = 1
                ORDER BY CASE m.period
                    WHEN N'DAILY' THEN 1 WHEN N'WEEKLY' THEN 2
                    WHEN N'MONTHLY' THEN 3 ELSE 4 END,
                    m.id DESC
                """);

        List<MissionConfig> out = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            JsonNode json = readJson(text(row.get("target_json")));
            String type = upper(readText(json, "type", "BET_AMOUNT"));
            String rewardType = upper(readText(json, "rewardType", "FIXED_CHIP"));
            long rewardChip = Math.max(0, readLong(json, "rewardChip", number(row.get("reward_chip"))));
            long rewardMin = Math.max(0, readLong(json, "rewardMinChip", rewardChip));
            long rewardMax = Math.max(rewardMin, readLong(json, "rewardMaxChip", rewardMin));
            long rawTarget = Math.max(0, readLong(json, "target",
                    readLong(json, "targetAmount", 0)));
            long depositTarget = ("DEPOSIT_WAGER".equals(type) || "GAME_DEPOSIT_WAGER".equals(type))
                    ? Math.max(0, readLong(json, "depositTarget", 0))
                    : 0;
            long wagerTarget = ("DEPOSIT_WAGER".equals(type) || "GAME_DEPOSIT_WAGER".equals(type))
                    ? Math.max(0, readLong(json, "wagerTarget", rawTarget))
                    : 0;
            long legacyTarget = switch (type) {
                case "LOGIN", "LOGIN_COUNT" -> Math.max(1, rawTarget);
                case "BET_AMOUNT", "BET_COUNT", "WIN_COUNT" -> rawTarget;
                default -> rawTarget;
            };

            out.add(new MissionConfig(
                    number(row.get("id")),
                    text(row.get("code")),
                    text(row.get("name")),
                    text(row.get("thumbnail_url")),
                    text(row.get("banner_url")),
                    upper(text(row.get("period"))),
                    type,
                    text(row.get("game_code")),
                    number(row.get("game_id")),
                    emptyFallback(text(row.get("game_name")), "Tất cả trò chơi"),
                    depositTarget,
                    wagerTarget,
                    legacyTarget,
                    rewardType,
                    rewardChip,
                    rewardMin,
                    rewardMax,
                    readText(json, "description", "")
            ));
        }
        return out;
    }

    private long ensureProgress(long userId, long missionId, String periodKey) {
        List<Long> ids = jdbcTemplate.query(
                "SELECT TOP 1 id FROM promo.mission_progress WHERE mission_id = ? AND user_id = ? AND period_key = ? ORDER BY id DESC",
                (rs, rowNum) -> rs.getLong(1),
                missionId,
                userId,
                periodKey
        );
        if (!ids.isEmpty()) {
            return ids.get(0);
        }

        try {
            Long id = jdbcTemplate.queryForObject("""
                    INSERT INTO promo.mission_progress(
                        mission_id, user_id, period_key, progress_json, status, updated_at
                    )
                    OUTPUT INSERTED.id
                    VALUES(?, ?, ?, N'{}', N'IN_PROGRESS', SYSUTCDATETIME())
                    """, Long.class, missionId, userId, periodKey);
            return id == null ? 0 : id;
        } catch (Exception duplicate) {
            return jdbcTemplate.queryForObject(
                    "SELECT TOP 1 id FROM promo.mission_progress WHERE mission_id = ? AND user_id = ? AND period_key = ? ORDER BY id DESC",
                    Long.class,
                    missionId,
                    userId,
                    periodKey
            );
        }
    }

    private Map<String, Object> loadProgress(long progressId) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT status, reward_amount, updated_at FROM promo.mission_progress WHERE id = ?",
                progressId
        );
        return rows.isEmpty() ? Map.of() : rows.get(0);
    }

    private long sumDeposit(long userId, PeriodWindow window) {
        // VNPAY trả pay_date theo giờ Việt Nam, trong khi các thao tác đối soát mới
        // lưu completed_at theo UTC. Tách hai trường hợp để các đơn SUCCESS đều được
        // tính đúng vào kỳ ngày/tuần/tháng và không phụ thuộc timezone của máy chạy.
        BigDecimal total = jdbcTemplate.queryForObject("""
                SELECT COALESCE(SUM(d.amount), 0)
                FROM payment.deposit_orders d
                WHERE d.user_id = ?
                  AND d.status IN (N'SUCCESS', N'COMPLETED', N'PAID')
                  AND (
                        (d.pay_date IS NOT NULL
                         AND d.pay_date >= ? AND d.pay_date < ?)
                        OR
                        (d.pay_date IS NULL
                         AND COALESCE(d.completed_at, d.created_at) >= ?
                         AND COALESCE(d.completed_at, d.created_at) < ?)
                      )
                """, BigDecimal.class,
                userId,
                Timestamp.valueOf(window.startBusiness),
                Timestamp.valueOf(window.endBusiness),
                Timestamp.valueOf(window.startUtc),
                Timestamp.valueOf(window.endUtc));
        return total == null ? 0 : total.longValue();
    }

    private long sumWager(long userId, long gameId, LocalDateTime startUtc, LocalDateTime endUtc) {
        String gameFilter = gameId > 0 ? " AND gr.game_id = ? " : "";
        String sql = """
                SELECT COALESCE(SUM(CAST(b.total_stake AS bigint)), 0)
                FROM [%s].[game].[bets] b
                INNER JOIN [%s].[game].[game_rounds] gr ON gr.id = b.round_id
                WHERE b.user_id = ?
                  AND b.status IN (N'PLACED', N'SETTLED')
                  AND b.placed_at >= ?
                  AND b.placed_at < ?
                """.formatted(HISTORY_DB, HISTORY_DB) + gameFilter;
        Long total = gameId > 0
                ? jdbcTemplate.queryForObject(sql, Long.class, userId, Timestamp.valueOf(startUtc), Timestamp.valueOf(endUtc), gameId)
                : jdbcTemplate.queryForObject(sql, Long.class, userId, Timestamp.valueOf(startUtc), Timestamp.valueOf(endUtc));
        return total == null ? 0 : total;
    }

    private long countBets(long userId, long gameId, LocalDateTime startUtc, LocalDateTime endUtc) {
        String gameFilter = gameId > 0 ? " AND gr.game_id = ? " : "";
        String sql = """
                SELECT COUNT_BIG(1)
                FROM [%s].[game].[bets] b
                INNER JOIN [%s].[game].[game_rounds] gr ON gr.id = b.round_id
                WHERE b.user_id = ?
                  AND b.status IN (N'PLACED', N'SETTLED')
                  AND b.placed_at >= ?
                  AND b.placed_at < ?
                """.formatted(HISTORY_DB, HISTORY_DB) + gameFilter;
        Long total = gameId > 0
                ? jdbcTemplate.queryForObject(sql, Long.class, userId, Timestamp.valueOf(startUtc), Timestamp.valueOf(endUtc), gameId)
                : jdbcTemplate.queryForObject(sql, Long.class, userId, Timestamp.valueOf(startUtc), Timestamp.valueOf(endUtc));
        return total == null ? 0 : total;
    }

    private long countWins(long userId, long gameId, LocalDateTime startUtc, LocalDateTime endUtc) {
        String gameFilter = gameId > 0 ? " AND gr.game_id = ? " : "";
        String sql = """
                SELECT COUNT_BIG(DISTINCT b.id)
                FROM [%s].[game].[bets] b
                INNER JOIN [%s].[game].[game_rounds] gr ON gr.id = b.round_id
                INNER JOIN [%s].[game].[bet_items] bi ON bi.bet_id = b.id
                WHERE b.user_id = ?
                  AND b.status = N'SETTLED'
                  AND bi.result_status = N'WIN'
                  AND b.placed_at >= ?
                  AND b.placed_at < ?
                """.formatted(HISTORY_DB, HISTORY_DB, HISTORY_DB) + gameFilter;
        Long total = gameId > 0
                ? jdbcTemplate.queryForObject(sql, Long.class, userId, Timestamp.valueOf(startUtc), Timestamp.valueOf(endUtc), gameId)
                : jdbcTemplate.queryForObject(sql, Long.class, userId, Timestamp.valueOf(startUtc), Timestamp.valueOf(endUtc));
        return total == null ? 0 : total;
    }

    private long countLogins(long userId, LocalDateTime startUtc, LocalDateTime endUtc) {
        Long total = jdbcTemplate.queryForObject("""
                SELECT COUNT_BIG(1)
                FROM core.security_events
                WHERE user_id = ?
                  AND UPPER(type) IN (N'LOGIN', N'MOBILE_LOGIN', N'LOGIN_SUCCESS')
                  AND created_at >= ?
                  AND created_at < ?
                """, Long.class,
                userId,
                Timestamp.valueOf(startUtc),
                Timestamp.valueOf(endUtc));
        return total == null ? 0 : total;
    }

    private String buildProgressJson(MissionConfig config, PeriodWindow window,
                                     long depositCurrent, long wagerCurrent,
                                     long metricCurrent, long metricTarget,
                                     int percent) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("type", config.type);
        value.put("periodKey", window.key);
        value.put("periodStart", window.startBusiness.toLocalDate().toString());
        value.put("periodEnd", window.endBusiness.minusNanos(1).toLocalDate().toString());
        value.put("depositAmount", depositCurrent);
        value.put("depositTarget", config.depositTarget);
        value.put("wagerAmount", wagerCurrent);
        value.put("wagerTarget", config.wagerTarget);
        value.put("current", metricTarget > 0 ? metricCurrent : percent);
        value.put("target", metricTarget > 0 ? metricTarget : 100);
        value.put("progressPercent", percent);
        if (config.gameCode != null && !config.gameCode.isBlank()) {
            value.put("gameCode", config.gameCode);
            value.put("gameName", config.gameName);
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            return "{}";
        }
    }

    private PeriodWindow currentWindow(String period) {
        ZonedDateTime now = ZonedDateTime.now(BUSINESS_ZONE);
        ZonedDateTime start;
        ZonedDateTime end;
        String key;

        switch (upper(period)) {
            case "WEEKLY" -> {
                start = now.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toLocalDate().atStartOfDay(BUSINESS_ZONE);
                end = start.plusWeeks(1);
                WeekFields wf = WeekFields.ISO;
                key = start.getYear() + "-W" + String.format(Locale.ROOT, "%02d", start.get(wf.weekOfWeekBasedYear()));
            }
            case "MONTHLY" -> {
                start = now.withDayOfMonth(1).toLocalDate().atStartOfDay(BUSINESS_ZONE);
                end = start.plusMonths(1);
                key = String.format(Locale.ROOT, "%04d-%02d", start.getYear(), start.getMonthValue());
            }
            case "ONCE" -> {
                start = LocalDate.of(2000, 1, 1).atStartOfDay(BUSINESS_ZONE);
                end = LocalDate.of(2100, 1, 1).atStartOfDay(BUSINESS_ZONE);
                key = "ONCE";
            }
            default -> {
                start = now.toLocalDate().atStartOfDay(BUSINESS_ZONE);
                end = start.plusDays(1);
                key = start.toLocalDate().toString();
            }
        }

        return new PeriodWindow(
                key,
                start.toLocalDateTime(),
                end.toLocalDateTime(),
                start.withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime(),
                end.withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime()
        );
    }

    private int combinedPercent(long deposit, long depositTarget, long wager, long wagerTarget) {
        int depositPercent = depositTarget <= 0 ? 100 : ratioPercent(deposit, depositTarget);
        int wagerPercent = wagerTarget <= 0 ? 100 : ratioPercent(wager, wagerTarget);
        return Math.min(depositPercent, wagerPercent);
    }

    private int ratioPercent(long current, long target) {
        if (target <= 0) return 0;
        return (int) Math.max(0, Math.min(100, (current * 100L) / target));
    }

    private long randomInclusive(long min, long max) {
        if (max <= min) return min;
        long bound = max - min + 1;
        long candidate = Math.floorMod(RANDOM.nextLong(), bound);
        return min + candidate;
    }

    private JsonNode readJson(String raw) {
        try {
            return objectMapper.readTree(raw == null || raw.isBlank() ? "{}" : raw);
        } catch (Exception ex) {
            try {
                return objectMapper.readTree("{}");
            } catch (Exception impossible) {
                throw new IllegalStateException(impossible);
            }
        }
    }

    private String readText(JsonNode root, String field, String fallback) {
        return root != null && root.has(field) && !root.get(field).isNull()
                ? emptyFallback(root.get(field).asText(), fallback)
                : fallback;
    }

    private long readLong(JsonNode root, String field, long fallback) {
        return root != null && root.has(field) && !root.get(field).isNull()
                ? root.get(field).asLong(fallback)
                : fallback;
    }

    private String metricLabel(String type) {
        return switch (upper(type)) {
            case "LOGIN", "LOGIN_COUNT" -> "Đăng nhập hợp lệ";
            case "BET_COUNT" -> "Ván cược hợp lệ";
            case "WIN_COUNT" -> "Ván thắng hợp lệ";
            case "BET_AMOUNT" -> "Cược hợp lệ";
            default -> "Tiến độ";
        };
    }

    private String metricSuffix(String type) {
        return switch (upper(type)) {
            case "LOGIN", "LOGIN_COUNT" -> "lần";
            case "BET_COUNT", "WIN_COUNT" -> "ván";
            case "BET_AMOUNT" -> "CHIP";
            default -> "";
        };
    }

    private String periodLabel(String period) {
        return switch (upper(period)) {
            case "WEEKLY" -> "Tuần";
            case "MONTHLY" -> "Tháng";
            case "ONCE" -> "Một lần";
            default -> "Ngày";
        };
    }

    private String statusLabel(String status) {
        return switch (upper(status)) {
            case "COMPLETED" -> "Có thể nhận";
            case "CLAIMED" -> "Đã nhận";
            default -> "Đang thực hiện";
        };
    }

    private String statusClass(String status) {
        return switch (upper(status)) {
            case "COMPLETED" -> "is-completed";
            case "CLAIMED" -> "is-claimed";
            default -> "is-progress";
        };
    }

    private String fmt(long value) {
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.US);
        symbols.setGroupingSeparator('.');
        return new DecimalFormat("#,##0", symbols).format(Math.max(0, value));
    }

    private long number(Object value) {
        if (value == null) return 0;
        if (value instanceof Number n) return n.longValue();
        try { return Long.parseLong(value.toString()); } catch (Exception ignored) { return 0; }
    }

    private boolean bool(Object value) {
        if (value instanceof Boolean b) return b;
        if (value instanceof Number n) return n.intValue() != 0;
        return value != null && ("true".equalsIgnoreCase(value.toString()) || "1".equals(value.toString()));
    }

    private String text(Object value) {
        return value == null ? "" : value.toString();
    }

    private String emptyFallback(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private String upper(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    private record MissionConfig(
            long id,
            String code,
            String name,
            String thumbnailUrl,
            String bannerUrl,
            String period,
            String type,
            String gameCode,
            long gameId,
            String gameName,
            long depositTarget,
            long wagerTarget,
            long legacyTarget,
            String rewardType,
            long rewardChip,
            long rewardMin,
            long rewardMax,
            String description
    ) {}

    private record PeriodWindow(
            String key,
            LocalDateTime startBusiness,
            LocalDateTime endBusiness,
            LocalDateTime startUtc,
            LocalDateTime endUtc
    ) {}

    public record MissionCenterVm(
            long totalCount,
            long dailyCount,
            long weeklyCount,
            long monthlyCount,
            long completedCount,
            long inProgressCount,
            long claimedCount,
            long claimableCount,
            List<MissionCardVm> rows
    ) {}

    public record MissionCardVm(
            long id,
            long progressId,
            String code,
            String name,
            String thumbnailUrl,
            String bannerUrl,
            String period,
            String periodLabel,
            String targetType,
            String gameCode,
            String gameName,
            String targetLabel,
            String description,
            long depositTarget,
            long depositCurrent,
            int depositPercent,
            long wagerTarget,
            long wagerCurrent,
            int wagerPercent,
            long targetValue,
            long currentValue,
            int progressPercent,
            String progressText,
            String progressLabel,
            String progressSuffix,
            String status,
            String statusLabel,
            String statusClass,
            String rewardType,
            long rewardChip,
            long rewardMinChip,
            long rewardMaxChip,
            long rewardAmount,
            String rewardText,
            boolean claimable,
            String periodKey,
            LocalDateTime updatedAt
    ) {}

    public record MissionClaimResult(
            boolean success,
            boolean alreadyClaimed,
            long rewardAmount,
            String rewardType,
            String message
    ) {}
}
