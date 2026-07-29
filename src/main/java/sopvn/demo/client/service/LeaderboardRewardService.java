package sopvn.demo.client.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.core.service.WalletService;
import sopvn.demo.game.service.LeaderBoardService;

import java.sql.Date;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class LeaderboardRewardService {

    /**
     * Leaderboard rewards are finalized according to Vietnam time. After 00:00 VN on a new day,
     * rewards for the previous daily leaderboard are issued; at 00:00 VN on Monday, rewards for
     * the previous week are issued; at 00:00 VN on the first day of the month, rewards for the
     * previous month are issued.
     */
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final JdbcTemplate jdbcTemplate;
    private final WalletService walletService;
    private final LeaderBoardService leaderBoardService;

    public LeaderboardRewardService(JdbcTemplate jdbcTemplate,
                                    WalletService walletService,
                                    LeaderBoardService leaderBoardService) {
        this.jdbcTemplate = jdbcTemplate;
        this.walletService = walletService;
        this.leaderBoardService = leaderBoardService;
    }

    @Scheduled(fixedDelay = 900000L, initialDelay = 60000L)
    public void syncScheduled() {
        try {
            syncLeaderboardRewardsForClosedPeriods();
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    /**
     * Creates claimable leaderboard rewards after the daily, weekly, or monthly period has ended.
     * No new table is created: rewards are stored in promo.mission_progress.
     */
    @Transactional
    public void syncLeaderboardRewardsForClosedPeriods() {
        // Do not rebuild closed periods here. Reason: when testing by forcing period_end into the past,
        // rebuilding from the History DB may delete or rewrite the forced data into the wrong period.
        // Current leaderboards are still rebuilt on the /leaderboard page; rewards are finalized from
        // leaderboard_entries of all completed periods that have not yet been rewarded.
        createRewardsForAllClosedPeriods("DAILY");
        createRewardsForAllClosedPeriods("WEEKLY");
        createRewardsForAllClosedPeriods("MONTHLY");
    }

    @Transactional
    public List<Map<String, Object>> findUserLeaderboardRewards(long userId) {
        syncLeaderboardRewardsForClosedPeriods();

        List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
            SELECT TOP 30
                   mp.id AS progress_id,
                   m.code AS mission_code,
                   m.name AS mission_name,
                   m.period,
                   m.reward_chip,
                   mp.status,
                   mp.updated_at,
                   JSON_VALUE(mp.progress_json, '$.scope') AS scope,
                   JSON_VALUE(mp.progress_json, '$.rank') AS rank_no,
                   JSON_VALUE(mp.progress_json, '$.score') AS score,
                   JSON_VALUE(mp.progress_json, '$.periodStart') AS period_start,
                   JSON_VALUE(mp.progress_json, '$.periodEnd') AS period_end,
                   JSON_VALUE(mp.progress_json, '$.gameName') AS game_name
            FROM promo.mission_progress mp
            INNER JOIN promo.missions m ON m.id = mp.mission_id
            WHERE mp.user_id = ?
              AND JSON_VALUE(m.target_json, '$.type') = N'LEADERBOARD_RANK'
            ORDER BY CASE mp.status WHEN N'COMPLETED' THEN 0 WHEN N'CLAIMED' THEN 1 ELSE 2 END,
                     mp.updated_at DESC,
                     mp.id DESC
        """, userId);

        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> m = new HashMap<>(r);
            long rewardChip = toLong(r.get("reward_chip"));
            long score = parseLong(r.get("score"));
            String scope = str(r.get("scope"));
            String status = str(r.get("status"));
            m.put("rewardText", fmt(rewardChip) + " CHIP");
            m.put("scoreText", fmt(score) + " points");
            m.put("scopeText", scopeText(scope));
            m.put("statusText", statusText(status));
            m.put("claimable", "COMPLETED".equalsIgnoreCase(status));
            m.put("claimed", "CLAIMED".equalsIgnoreCase(status));
            m.put("periodText", periodText(str(r.get("period_start")), str(r.get("period_end"))));
            out.add(m);
        }
        return out;
    }

    @Transactional
    public String claimLeaderboardReward(long userId, long progressId) {
        syncLeaderboardRewardsForClosedPeriods();

        List<Map<String, Object>> rows = jdbcTemplate.queryForList("""
            SELECT TOP 1
                   mp.id AS progress_id,
                   mp.user_id,
                   mp.status,
                   mp.progress_json,
                   m.id AS mission_id,
                   m.code AS mission_code,
                   m.name AS mission_name,
                   m.reward_chip,
                   m.is_active,
                   JSON_VALUE(m.target_json, '$.type') AS target_type
            FROM promo.mission_progress mp
            INNER JOIN promo.missions m ON m.id = mp.mission_id
            WHERE mp.id = ? AND mp.user_id = ?
        """, progressId, userId);

        if (rows.isEmpty()) {
            throw new IllegalArgumentException("Leaderboard reward not found.");
        }

        Map<String, Object> row = rows.get(0);
        String status = str(row.get("status"));
        String targetType = str(row.get("target_type"));
        boolean active = toBoolean(row.get("is_active"));
        long rewardChip = toLong(row.get("reward_chip"));

        if (!active || !"LEADERBOARD_RANK".equalsIgnoreCase(targetType)) {
            throw new IllegalArgumentException("This leaderboard reward is no longer valid.");
        }
        if ("CLAIMED".equalsIgnoreCase(status)) {
            return "This reward has already been claimed.";
        }
        if (!"COMPLETED".equalsIgnoreCase(status)) {
            throw new IllegalArgumentException("This reward is not yet eligible to be claimed.");
        }
        if (rewardChip <= 0) {
            throw new IllegalArgumentException("The leaderboard reward configuration is invalid.");
        }

        long walletId = walletService.ensureWallet(userId);
        walletService.credit(walletId, "BONUS", rewardChip, "LEADERBOARD_MISSION", progressId, "LB_REWARD_" + progressId);

        jdbcTemplate.update("""
            UPDATE promo.mission_progress
            SET status = N'CLAIMED',
                updated_at = SYSUTCDATETIME(),
                progress_json = JSON_MODIFY(progress_json, '$.claimedAt', CONVERT(nvarchar(33), SYSUTCDATETIME(), 126))
            WHERE id = ? AND user_id = ? AND status = N'COMPLETED'
        """, progressId, userId);

        return "Successfully claimed " + fmt(rewardChip) + " CHIP from the leaderboard reward.";
    }

    private void createRewardsForAllClosedPeriods(String scope) {
        jdbcTemplate.update("""
            INSERT INTO promo.mission_progress (mission_id, user_id, progress_json, status, updated_at)
            SELECT m.id,
                   ranked.user_id,
                   CONCAT(
                        N'{"type":"LEADERBOARD_RANK",',
                        N'"scope":"', ranked.scope, N'",',
                        N'"periodStart":"', CONVERT(nvarchar(10), CAST(ranked.period_start AS date), 23), N'",',
                        N'"periodEnd":"', CONVERT(nvarchar(10), DATEADD(day, -1, CAST(ranked.period_end AS date)), 23), N'",',
                        N'"rank":', ranked.rank, N',',
                        N'"score":', ranked.score, N',',
                        N'"gameName":"', STRING_ESCAPE(COALESCE(ranked.game_name, N'Overall'), 'json'), N'"}'
                   ),
                   N'COMPLETED',
                   SYSUTCDATETIME()
            FROM promo.missions m
            INNER JOIN (
                SELECT agg.scope,
                       agg.period_start,
                       agg.period_end,
                       agg.user_id,
                       agg.score,
                       agg.rank,
                       N'Overall' AS game_name
                FROM (
                    SELECT lb.scope,
                           lb.period_start,
                           lb.period_end,
                           le.user_id,
                           SUM(CAST(le.score AS bigint)) AS score,
                           ROW_NUMBER() OVER (
                               PARTITION BY lb.scope, lb.period_start, lb.period_end
                               ORDER BY SUM(CAST(le.score AS bigint)) DESC, le.user_id ASC
                           ) AS rank
                    FROM game.leaderboards lb
                    INNER JOIN game.leaderboard_entries le ON le.leaderboard_id = lb.id
                    WHERE lb.scope = ?
                      AND lb.period_end <= CAST(SWITCHOFFSET(SYSDATETIMEOFFSET(), '+07:00') AS date)
                    GROUP BY lb.scope, lb.period_start, lb.period_end, le.user_id
                ) agg
                WHERE agg.rank <= 10
                  AND agg.score > 0
            ) ranked
              ON ranked.rank BETWEEN TRY_CONVERT(int, JSON_VALUE(m.target_json, '$.rankFrom'))
                                  AND TRY_CONVERT(int, JSON_VALUE(m.target_json, '$.rankTo'))
            WHERE m.is_active = 1
              AND JSON_VALUE(m.target_json, '$.type') = N'LEADERBOARD_RANK'
              AND JSON_VALUE(m.target_json, '$.scope') = ranked.scope
              AND NOT EXISTS (
                    SELECT 1
                    FROM promo.mission_progress mp
                    WHERE mp.mission_id = m.id
                      AND mp.user_id = ranked.user_id
                      AND JSON_VALUE(mp.progress_json, '$.type') = N'LEADERBOARD_RANK'
                      AND JSON_VALUE(mp.progress_json, '$.periodStart') = CONVERT(nvarchar(10), CAST(ranked.period_start AS date), 23)
                      AND JSON_VALUE(mp.progress_json, '$.periodEnd') = CONVERT(nvarchar(10), DATEADD(day, -1, CAST(ranked.period_end AS date)), 23)
                      AND JSON_VALUE(mp.progress_json, '$.gameName') = COALESCE(ranked.game_name, N'Overall')
              )
        """, scope);
    }

    private LocalDate previousDay() {
        return LocalDate.now(BUSINESS_ZONE).minusDays(1);
    }

    private LocalDate previousWeekStart() {
        return LocalDate.now(BUSINESS_ZONE).with(DayOfWeek.MONDAY).minusWeeks(1);
    }

    private LocalDate previousMonthStart() {
        return LocalDate.now(BUSINESS_ZONE).withDayOfMonth(1).minusMonths(1);
    }

    private String fmt(long v) {
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.US);
        return new DecimalFormat("#,###", symbols).format(v);
    }

    private String str(Object v) {
        return v == null ? "" : String.valueOf(v);
    }

    private long toLong(Object v) {
        if (v == null) return 0L;
        if (v instanceof Number n) return n.longValue();
        return parseLong(v);
    }

    private long parseLong(Object v) {
        if (v == null) return 0L;
        try {
            return Long.parseLong(String.valueOf(v));
        } catch (Exception ex) {
            return 0L;
        }
    }

    private boolean toBoolean(Object v) {
        if (v == null) return false;
        if (v instanceof Boolean b) return b;
        if (v instanceof Number n) return n.intValue() != 0;
        return "true".equalsIgnoreCase(String.valueOf(v)) || "1".equals(String.valueOf(v));
    }

    private String scopeText(String scope) {
        return switch (scope == null ? "" : scope.toUpperCase(Locale.ROOT)) {
            case "WEEKLY" -> "Weekly leaderboard";
            case "MONTHLY" -> "Monthly leaderboard";
            default -> "Daily leaderboard";
        };
    }

    private String statusText(String status) {
        return switch (status == null ? "" : status.toUpperCase(Locale.ROOT)) {
            case "CLAIMED" -> "Claimed";
            case "COMPLETED" -> "Ready to claim";
            default -> "Processing";
        };
    }

    private String periodText(String start, String end) {
        if (start == null || start.isBlank()) return "Leaderboard period";
        if (end == null || end.isBlank() || start.equals(end)) return start;
        return start + " - " + end;
    }
}