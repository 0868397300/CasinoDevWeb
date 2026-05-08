package sopvn.demo.game.service;

import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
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
    private static final String GAME_CODE_CRASH = "CRASH_01";
    private static final String SCOPE_DAILY = "DAILY";
    private static final List<String> GENERIC_PAYOUT_GAMES = List.of(
            "BACCARAT_01",
            "TAIXIU_01",
            "QC_01",
            "PLINKO_DT_01",
            "HILO_DT_01",
            "SLOTS_MJ_01"
    );

    @Autowired
    private LeaderBoardRepository leaderBoardRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public Page<LeaderboardEntity> getPaging(long gameId, int page, int size) {
        try {
            if (page < 0) {
                page = 0;
            }
            if (size <= 0) {
                size = 10;
            }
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

            if (start == null || end == null || scope == null || gameId == null) {
                return 0;
            }
            if (end.isBefore(start)) {
                return 3;
            }

            long days = ChronoUnit.DAYS.between(start, end) + 1;
            if ("WEEKLY".equals(scope) && days != 7) {
                return 4;
            }
            if ("MONTHLY".equals(scope)) {
                if (start.getMonth() != end.getMonth() || start.getYear() != end.getYear()) {
                    return 5;
                }
                int lengthOfMonth = start.lengthOfMonth();
                if (days != lengthOfMonth) {
                    return 5;
                }
            }

            boolean isOverlap = leaderBoardRepository.existsOverlap(gameId, scope, start, end);
            if (isOverlap) {
                return 2;
            }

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

            if (start == null || end == null || scope == null || gameId == null || id == null) {
                return 0;
            }

            if (end.isBefore(start)) {
                return 3;
            }

            long days = ChronoUnit.DAYS.between(start, end) + 1;
            if ("WEEKLY".equals(scope) && days != 7) {
                return 4;
            }
            if ("MONTHLY".equals(scope)) {
                if (start.getMonth() != end.getMonth() || start.getYear() != end.getYear()) {
                    return 5;
                }
                int lengthOfMonth = start.lengthOfMonth();
                if (days != lengthOfMonth) {
                    return 5;
                }
            }

            boolean isOverlap = leaderBoardRepository.existsOverlapForUpdate(gameId, scope, start, end, id);
            if (isOverlap) {
                return 2;
            }

            leaderBoardRepository.save(item);
            return 1;
        } catch (Exception e) {
            e.printStackTrace();
            return 0;
        }
    }

    public int delete(long id) {
        try {
            if (!leaderBoardRepository.existsById(id)) {
                return 0;
            }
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
    public void rebuildDailyLeaderboardsScheduled() {
        try {
            rebuildCrashDailyLeaderboardByCashout();
        } catch (Exception e) {
            e.printStackTrace();
        }

        for (String gameCode : GENERIC_PAYOUT_GAMES) {
            try {
                rebuildDailyLeaderboardByPayout(gameCode);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    @Transactional
    public void rebuildDailyLeaderboardByPayout(String gameCode) {
        LocalDate today = LocalDate.now();
        LocalDate tomorrow = today.plusDays(1);
        rebuildLeaderboardByPayout(gameCode, SCOPE_DAILY, today, tomorrow);
    }

    @Transactional
    public void rebuildLeaderboardByPayout(String gameCode, String scope, LocalDate periodStart, LocalDate periodEndExclusive) {
        Long gameId = jdbcTemplate.query(
                "SELECT TOP 1 id FROM [" + CORE_DB + "].[game].[games] WHERE code = ?",
                rs -> rs.next() ? rs.getLong(1) : null,
                gameCode
        );

        if (gameId == null) {
            throw new IllegalStateException("Không tìm thấy game " + gameCode + " trong Core DB");
        }

        Long leaderboardId = ensureLeaderboard(scope, gameId, periodStart, periodEndExclusive);
        if (leaderboardId == null) {
            throw new IllegalStateException("Không tạo được leaderboard cho game " + gameCode);
        }

        jdbcTemplate.update(
                "DELETE FROM [" + CORE_DB + "].[game].[leaderboard_entries] WHERE leaderboard_id = ?",
                leaderboardId
        );

        LocalDateTime from = periodStart.atStartOfDay();
        LocalDateTime to = periodEndExclusive.atStartOfDay();

        jdbcTemplate.update(
                "INSERT INTO [" + CORE_DB + "].[game].[leaderboard_entries] " +
                "(leaderboard_id, user_id, score, rank) " +
                "SELECT ?, ranked.user_id, ranked.score, ranked.rank " +
                "FROM ( " +
                "   SELECT b.user_id, " +
                "          SUM(ISNULL(bi.payout, 0)) AS score, " +
                "          ROW_NUMBER() OVER (ORDER BY SUM(ISNULL(bi.payout, 0)) DESC, b.user_id ASC) AS rank " +
                "   FROM [" + HISTORY_DB + "].[game].[bets] b " +
                "   INNER JOIN [" + HISTORY_DB + "].[game].[bet_items] bi ON bi.bet_id = b.id " +
                "   INNER JOIN [" + HISTORY_DB + "].[game].[game_rounds] gr ON gr.id = b.round_id " +
                "   INNER JOIN [" + CORE_DB + "].[core].[users] u ON u.id = b.user_id " +
                "   WHERE gr.game_id = ? " +
                "     AND ISNULL(b.status, N'') <> N'CANCELED' " +
                "     AND b.placed_at >= ? AND b.placed_at < ? " +
                "   GROUP BY b.user_id " +
                ") ranked " +
                "WHERE ranked.score > 0",
                leaderboardId,
                gameId,
                java.sql.Timestamp.valueOf(from),
                java.sql.Timestamp.valueOf(to)
        );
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

        if (leaderboardId != null) {
            return leaderboardId;
        }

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

    @Transactional
    public void rebuildCrashDailyLeaderboardByCashout() {
        LocalDate today = LocalDate.now();
        LocalDate tomorrow = today.plusDays(1);

        Long gameId = jdbcTemplate.queryForObject(
                "SELECT TOP 1 id FROM [" + CORE_DB + "].[game].[games] WHERE code = ?",
                Long.class,
                GAME_CODE_CRASH
        );

        if (gameId == null) {
            throw new IllegalStateException("Không tìm thấy game CRASH_01 trong Core DB");
        }

        Long leaderboardId = ensureLeaderboard(SCOPE_DAILY, gameId, today, tomorrow);
        if (leaderboardId == null) {
            throw new IllegalStateException("Không tạo được leaderboard CRASH_01");
        }

        jdbcTemplate.update(
                "DELETE FROM [" + CORE_DB + "].[game].[leaderboard_entries] WHERE leaderboard_id = ?",
                leaderboardId
        );

        jdbcTemplate.update(
                "INSERT INTO [" + CORE_DB + "].[game].[leaderboard_entries] " +
                "(leaderboard_id, user_id, score, rank) " +
                "SELECT ?, ranked.user_id, ranked.score, ranked.rank " +
                "FROM ( " +
                "   SELECT cc.user_id, SUM(cc.cashout_amount) AS score, " +
                "          ROW_NUMBER() OVER (ORDER BY SUM(cc.cashout_amount) DESC, cc.user_id ASC) AS rank " +
                "   FROM [" + HISTORY_DB + "].[game].[crash_cashouts] cc " +
                "   INNER JOIN [" + CORE_DB + "].[core].[users] u ON u.id = cc.user_id " +
                "   WHERE cc.cashout_at >= ? AND cc.cashout_at < ? " +
                "   GROUP BY cc.user_id " +
                ") ranked WHERE ranked.score > 0",
                leaderboardId,
                Date.valueOf(today),
                Date.valueOf(tomorrow)
        );
    }
}
