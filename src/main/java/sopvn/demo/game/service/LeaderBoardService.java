package sopvn.demo.game.service;

import java.sql.Date;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import sopvn.demo.game.entity.LeaderboardEntity;
import sopvn.demo.game.repository.LeaderBoardRepository;

@Service
public class LeaderBoardService {

    private static final String CORE_DB = "CasinoSimPlatform_Core";
    private static final String HISTORY_DB = "CasinoSimPlatform_History";
    private static final String SCOPE_DAILY = "DAILY";
    private static final String SCOPE_WEEKLY = "WEEKLY";
    private static final String SCOPE_MONTHLY = "MONTHLY";
    /**
     * Kỳ BXH tính theo giờ Việt Nam: ngày mới 00:00 VN, tuần mới thứ 2 00:00 VN,
     * tháng mới ngày 1 00:00 VN. History DB đang ghi thời gian bằng SYSUTCDATETIME(),
     * nên khi query phải đổi mốc VN sang UTC để không bị lệch ngày/trễ trả thưởng.
     */
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    @Autowired
    private LeaderBoardRepository leaderBoardRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public Page<LeaderboardEntity> getPaging(long gameId, int page, int size) {
        try {
            if (page < 0) page = 0;
            if (size <= 0) size = 10;
            return leaderBoardRepository.findTopLeaderBoard(gameId, PageRequest.of(page, size));
        } catch (Exception e) {
            e.printStackTrace();
            return Page.empty();
        }
    }

    public int add(LeaderboardEntity item) {
        try {
            Long gameId = item.getGame().getId();
            String scope = item.getScope();
            LocalDate start = item.getPeriodStart();
            LocalDate end = item.getPeriodEnd();

            if (start == null || end == null || scope == null || gameId == null) return 0;
            if (end.isBefore(start)) return 3;

            long days = ChronoUnit.DAYS.between(start, end) + 1;
            if ("WEEKLY".equals(scope) && days != 7) return 4;
            if ("MONTHLY".equals(scope)) {
                if (start.getMonth() != end.getMonth() || start.getYear() != end.getYear()) return 5;
                if (days != start.lengthOfMonth()) return 5;
            }

            boolean isOverlap = leaderBoardRepository.existsOverlap(gameId, scope, start, end);
            if (isOverlap) return 2;

            leaderBoardRepository.save(item);
            return 1;
        } catch (Exception e) {
            e.printStackTrace();
            return 0;
        }
    }

    public int update(LeaderboardEntity item) {
        try {
            Long gameId = item.getGame().getId();
            String scope = item.getScope();
            LocalDate start = item.getPeriodStart();
            LocalDate end = item.getPeriodEnd();
            Long id = item.getId();

            if (start == null || end == null || scope == null || gameId == null || id == null) return 0;
            if (end.isBefore(start)) return 3;

            long days = ChronoUnit.DAYS.between(start, end) + 1;
            if ("WEEKLY".equals(scope) && days != 7) return 4;
            if ("MONTHLY".equals(scope)) {
                if (start.getMonth() != end.getMonth() || start.getYear() != end.getYear()) return 5;
                if (days != start.lengthOfMonth()) return 5;
            }

            boolean isOverlap = leaderBoardRepository.existsOverlapForUpdate(gameId, scope, start, end, id);
            if (isOverlap) return 2;

            leaderBoardRepository.save(item);
            return 1;
        } catch (Exception e) {
            e.printStackTrace();
            return 0;
        }
    }

    public int delete(long id) {
        try {
            if (!leaderBoardRepository.existsById(id)) return 0;
            leaderBoardRepository.deleteById(id);
            return 1;
        } catch (Exception e) {
            e.printStackTrace();
            return 0;
        }
    }

    public LeaderboardEntity getLeaderboardById(long id) {
        try {
            return leaderBoardRepository.findById(id).orElse(null);
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    @Scheduled(fixedDelay = 300000L, initialDelay = 30000L)
    public void rebuildCurrentLeaderboardsScheduled() {
        try {
            rebuildCurrentLeaderboards();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * Dùng cho API BXH: mở trang là rebuild lại ngay để chắc chắn có điểm mới từ History DB.
     */
    @Transactional
    public void rebuildCurrentLeaderboards() {
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        rebuildLeaderboardsByPayoutForAllGames(SCOPE_DAILY, today, today.plusDays(1));

        LocalDate weekStart = today.with(DayOfWeek.MONDAY);
        rebuildLeaderboardsByPayoutForAllGames(SCOPE_WEEKLY, weekStart, weekStart.plusDays(7));

        LocalDate monthStart = today.withDayOfMonth(1);
        rebuildLeaderboardsByPayoutForAllGames(SCOPE_MONTHLY, monthStart, monthStart.plusMonths(1));
    }

    /**
     * Dùng cho thưởng BXH: rebuild lại kỳ đã kết thúc trước khi tạo nhiệm vụ chờ nhận.
     */
    @Transactional
    public void rebuildClosedLeaderboardsForRewards() {
        LocalDate today = LocalDate.now(BUSINESS_ZONE);

        LocalDate yesterday = today.minusDays(1);
        rebuildLeaderboardsByPayoutForAllGames(SCOPE_DAILY, yesterday, today);

        LocalDate thisWeekStart = today.with(DayOfWeek.MONDAY);
        LocalDate previousWeekStart = thisWeekStart.minusWeeks(1);
        rebuildLeaderboardsByPayoutForAllGames(SCOPE_WEEKLY, previousWeekStart, thisWeekStart);

        LocalDate thisMonthStart = today.withDayOfMonth(1);
        LocalDate previousMonthStart = thisMonthStart.minusMonths(1);
        rebuildLeaderboardsByPayoutForAllGames(SCOPE_MONTHLY, previousMonthStart, thisMonthStart);
    }

    @Transactional
    public void rebuildDailyLeaderboardByPayout(String gameCode) {
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        rebuildLeaderboardByPayout(gameCode, SCOPE_DAILY, today, today.plusDays(1));
    }

    @Transactional
    public void rebuildLeaderboardByPayout(String gameCode, String scope, LocalDate periodStart, LocalDate periodEndExclusive) {
        Long gameId = jdbcTemplate.query(
                "SELECT TOP 1 id FROM [" + CORE_DB + "].[game].[games] WHERE code = ?",
                rs -> rs.next() ? rs.getLong(1) : null,
                gameCode
        );
        if (gameId == null) throw new IllegalStateException("Không tìm thấy game " + gameCode + " trong Core DB");
        rebuildLeaderboardByPayoutForGameId(gameId, scope, periodStart, periodEndExclusive);
    }

    @Transactional
    public void rebuildLeaderboardsByPayoutForAllGames(String scope, LocalDate periodStart, LocalDate periodEndExclusive) {
        LocalDateTime from = toUtcStart(periodStart);
        LocalDateTime to = toUtcStart(periodEndExclusive);

        List<Long> gameIds = jdbcTemplate.queryForList("""
            SELECT DISTINCT gr.game_id
            FROM [CasinoSimPlatform_History].[game].[game_rounds] gr
            INNER JOIN [CasinoSimPlatform_History].[game].[bets] b ON b.round_id = gr.id
            INNER JOIN [CasinoSimPlatform_History].[game].[bet_items] bi ON bi.bet_id = b.id
            INNER JOIN [CasinoSimPlatform_Core].[game].[games] g ON g.id = gr.game_id
            WHERE b.placed_at >= ? AND b.placed_at < ?
              AND ISNULL(b.status, N'') <> N'CANCELED'
              AND CAST(ISNULL(bi.payout, 0) AS bigint) > CAST(ISNULL(bi.stake, 0) AS bigint)
        """, Long.class, java.sql.Timestamp.valueOf(from), java.sql.Timestamp.valueOf(to));

        for (Long gameId : gameIds) {
            if (gameId != null) {
                rebuildLeaderboardByPayoutForGameId(gameId, scope, periodStart, periodEndExclusive);
            }
        }
    }

    private void rebuildLeaderboardByPayoutForGameId(Long gameId, String scope, LocalDate periodStart, LocalDate periodEndExclusive) {
        Long leaderboardId = ensureLeaderboard(scope, gameId, periodStart, periodEndExclusive);
        if (leaderboardId == null) {
            throw new IllegalStateException("Không tạo được leaderboard cho game_id=" + gameId);
        }

        jdbcTemplate.update("DELETE FROM [" + CORE_DB + "].[game].[leaderboard_entries] WHERE leaderboard_id = ?", leaderboardId);

        LocalDateTime from = toUtcStart(periodStart);
        LocalDateTime to = toUtcStart(periodEndExclusive);

        jdbcTemplate.update("""
            INSERT INTO [CasinoSimPlatform_Core].[game].[leaderboard_entries]
            (leaderboard_id, user_id, score, rank)
            SELECT ?, ranked.user_id, ranked.score, ranked.rank
            FROM (
                SELECT b.user_id,
                       SUM(CASE
                               WHEN CAST(ISNULL(bi.payout, 0) AS bigint) > CAST(ISNULL(bi.stake, 0) AS bigint)
                               THEN CAST(ISNULL(bi.payout, 0) AS bigint) - CAST(ISNULL(bi.stake, 0) AS bigint)
                               ELSE 0
                           END) AS score,
                       ROW_NUMBER() OVER (ORDER BY SUM(CASE
                               WHEN CAST(ISNULL(bi.payout, 0) AS bigint) > CAST(ISNULL(bi.stake, 0) AS bigint)
                               THEN CAST(ISNULL(bi.payout, 0) AS bigint) - CAST(ISNULL(bi.stake, 0) AS bigint)
                               ELSE 0
                           END) DESC, b.user_id ASC) AS rank
                FROM [CasinoSimPlatform_History].[game].[bets] b
                INNER JOIN [CasinoSimPlatform_History].[game].[bet_items] bi ON bi.bet_id = b.id
                INNER JOIN [CasinoSimPlatform_History].[game].[game_rounds] gr ON gr.id = b.round_id
                INNER JOIN [CasinoSimPlatform_Core].[core].[users] u ON u.id = b.user_id
                WHERE gr.game_id = ?
                  AND ISNULL(b.status, N'') <> N'CANCELED'
                  AND b.placed_at >= ? AND b.placed_at < ?
                GROUP BY b.user_id
            ) ranked
            WHERE ranked.score > 0
        """, leaderboardId, gameId, java.sql.Timestamp.valueOf(from), java.sql.Timestamp.valueOf(to));
    }

    private LocalDateTime toUtcStart(LocalDate businessDate) {
        return businessDate
                .atStartOfDay(BUSINESS_ZONE)
                .withZoneSameInstant(ZoneOffset.UTC)
                .toLocalDateTime();
    }

    private Long ensureLeaderboard(String scope, Long gameId, LocalDate periodStart, LocalDate periodEnd) {
        Long leaderboardId = jdbcTemplate.query(
                "SELECT TOP 1 id FROM [" + CORE_DB + "].[game].[leaderboards] WHERE scope = ? AND game_id = ? AND period_start = ? AND period_end = ?",
                rs -> rs.next() ? rs.getLong(1) : null,
                scope,
                gameId,
                Date.valueOf(periodStart),
                Date.valueOf(periodEnd)
        );

        if (leaderboardId != null) return leaderboardId;

        jdbcTemplate.update(
                "INSERT INTO [" + CORE_DB + "].[game].[leaderboards] (scope, game_id, period_start, period_end) VALUES (?, ?, ?, ?)",
                scope,
                gameId,
                Date.valueOf(periodStart),
                Date.valueOf(periodEnd)
        );

        return jdbcTemplate.query(
                "SELECT TOP 1 id FROM [" + CORE_DB + "].[game].[leaderboards] WHERE scope = ? AND game_id = ? AND period_start = ? AND period_end = ? ORDER BY id DESC",
                rs -> rs.next() ? rs.getLong(1) : null,
                scope,
                gameId,
                Date.valueOf(periodStart),
                Date.valueOf(periodEnd)
        );
    }
}
