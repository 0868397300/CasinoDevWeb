package sopvn.demo.client.controller;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.core.dto.LeaderboardGameDto;
import sopvn.demo.core.dto.LeaderboardRowDto;
import sopvn.demo.game.service.LeaderBoardService;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class LeaderboardApiController {

    @PersistenceContext
    private EntityManager em;

    private final LeaderBoardService leaderBoardService;

    public LeaderboardApiController(LeaderBoardService leaderBoardService) {
        this.leaderBoardService = leaderBoardService;
    }

    @GetMapping("/leaderboards")
    public Map<String, Object> leaderboards(@RequestParam(value = "scope", defaultValue = "DAILY") String scope,
                                            @RequestParam(value = "gameCode", required = false) String gameCode,
                                            @RequestParam(value = "limit", defaultValue = "20") int limit,
                                            HttpSession session) {
        String safeScope = normalizeScope(scope);
        String safeGameCode = normalizeGameCode(gameCode);
        int safeLimit = Math.min(50, Math.max(10, limit));
        Long currentUserId = AuthSession.getUserId(session);

        try {
            leaderBoardService.rebuildCurrentLeaderboards();
        } catch (Exception ex) {
            ex.printStackTrace();
        }

        Map<String, Object> res = new HashMap<>();
        res.put("scope", safeScope);
        res.put("scopeText", scopeText(safeScope));
        res.put("gameCode", safeGameCode);
        res.put("games", findGames(safeScope));
        res.put("period", findPeriod(safeScope, safeGameCode));
        res.put("rows", findRows(safeScope, safeGameCode, safeLimit, currentUserId));
        res.put("myRank", currentUserId == null ? null : findMyRank(safeScope, safeGameCode, currentUserId));
        res.put("summary", summary(safeScope, safeGameCode));
        res.put("serverTime", LocalDateTime.now());
        return res;
    }

    private List<LeaderboardGameDto> findGames(String scope) {
        try {
            @SuppressWarnings("unchecked")
            List<Object[]> rows = em.createNativeQuery("""
                SELECT DISTINCT g.id, g.code, COALESCE(g.name, g.code) AS game_name
                FROM game.leaderboards lb
                INNER JOIN game.games g ON g.id = lb.game_id
                WHERE lb.scope = ?
                ORDER BY game_name ASC
            """).setParameter(1, scope).getResultList();

            List<LeaderboardGameDto> out = new ArrayList<>();
            for (Object[] r : rows) {
                out.add(new LeaderboardGameDto(toLongObj(r[0]), toStr(r[1]), toStr(r[2])));
            }
            return out;
        } catch (Exception ex) {
            return List.of();
        }
    }

    private Map<String, Object> findPeriod(String scope, String gameCode) {
        Map<String, Object> m = new HashMap<>();
        try {
            String gameFilter = gameCode == null || gameCode.isBlank() ? "" : " AND g.code = ? ";
            Query q = em.createNativeQuery("""
                SELECT TOP 1 lb.period_start, lb.period_end
                FROM game.leaderboards lb
                LEFT JOIN game.games g ON g.id = lb.game_id
                WHERE lb.scope = ?
                  AND lb.period_start <= CAST(SWITCHOFFSET(SYSDATETIMEOFFSET(), '+07:00') AS date)
                  AND lb.period_end > CAST(SWITCHOFFSET(SYSDATETIMEOFFSET(), '+07:00') AS date)
                """ + gameFilter + """
                ORDER BY lb.period_start DESC, lb.period_end DESC, lb.id DESC
            """);
            q.setParameter(1, scope);
            if (!gameFilter.isBlank()) q.setParameter(2, gameCode);
            @SuppressWarnings("unchecked")
            List<Object[]> rows = q.getResultList();
            if (rows.isEmpty()) {
                q = em.createNativeQuery("""
                    SELECT TOP 1 lb.period_start, lb.period_end
                    FROM game.leaderboards lb
                    LEFT JOIN game.games g ON g.id = lb.game_id
                    WHERE lb.scope = ?
                    """ + gameFilter + """
                    ORDER BY lb.period_start DESC, lb.period_end DESC, lb.id DESC
                """);
                q.setParameter(1, scope);
                if (!gameFilter.isBlank()) q.setParameter(2, gameCode);
                rows = q.getResultList();
            }
            if (!rows.isEmpty()) {
                LocalDate start = toDate(rows.get(0)[0]);
                LocalDate end = toDate(rows.get(0)[1]);
                m.put("start", start == null ? null : start.toString());
                m.put("end", end == null ? null : end.toString());
                m.put("text", formatPeriod(start, end));
            } else {
                m.put("text", "No ranking period available");
            }
        } catch (Exception ex) {
            m.put("text", "No ranking period available");
        }
        return m;
    }

    private List<LeaderboardRowDto> findRows(String scope, String gameCode, int limit, Long currentUserId) {
        try {
            if (gameCode == null || gameCode.isBlank()) {
                return findAllGameRows(scope, limit, currentUserId);
            }
            return findSingleGameRows(scope, gameCode, limit, currentUserId);
        } catch (Exception ex) {
            return List.of();
        }
    }

    private List<LeaderboardRowDto> findAllGameRows(String scope, int limit, Long currentUserId) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = em.createNativeQuery("""
            WITH active_lbs AS (
                SELECT lb.id, lb.game_id
                FROM game.leaderboards lb
                WHERE lb.scope = ?
                  AND lb.period_start <= CAST(SWITCHOFFSET(SYSDATETIMEOFFSET(), '+07:00') AS date)
                  AND lb.period_end > CAST(SWITCHOFFSET(SYSDATETIMEOFFSET(), '+07:00') AS date)
            ), fallback_lbs AS (
                SELECT lb.id, lb.game_id
                FROM game.leaderboards lb
                WHERE lb.scope = ?
                  AND NOT EXISTS (SELECT 1 FROM active_lbs)
                  AND lb.period_start = (SELECT MAX(period_start) FROM game.leaderboards WHERE scope = ?)
            ), chosen_lbs AS (
                SELECT * FROM active_lbs
                UNION ALL
                SELECT * FROM fallback_lbs
            ), scores AS (
                SELECT le.user_id,
                       SUM(CAST(le.score AS bigint)) AS score,
                       COUNT(DISTINCT cl.game_id) AS games_count
                FROM chosen_lbs cl
                INNER JOIN game.leaderboard_entries le ON le.leaderboard_id = cl.id
                GROUP BY le.user_id
            ), ranked AS (
                SELECT s.user_id,
                       s.score,
                       s.games_count,
                       ROW_NUMBER() OVER (ORDER BY s.score DESC, s.user_id ASC) AS computed_rank
                FROM scores s
            )
            SELECT TOP (?) r.user_id,
                   COALESCE(u.username, N'Player') AS username,
                   r.score,
                   r.computed_rank,
                   r.games_count
            FROM ranked r
            LEFT JOIN core.users u ON u.id = r.user_id
            ORDER BY r.computed_rank ASC
        """).setParameter(1, scope)
            .setParameter(2, scope)
            .setParameter(3, scope)
            .setParameter(4, limit)
            .getResultList();

        List<LeaderboardRowDto> out = new ArrayList<>();
        for (Object[] r : rows) {
            LeaderboardRowDto dto = baseRow(r[0], r[1], r[2], r[3], currentUserId);
            dto.setGamesCount(toIntObj(r[4]));
            dto.setGameName("Overall");
            out.add(dto);
        }
        return out;
    }

    private List<LeaderboardRowDto> findSingleGameRows(String scope, String gameCode, int limit, Long currentUserId) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = em.createNativeQuery("""
            WITH active_lb AS (
                SELECT TOP 1 lb.id, lb.game_id
                FROM game.leaderboards lb
                INNER JOIN game.games g ON g.id = lb.game_id
                WHERE lb.scope = ?
                  AND g.code = ?
                  AND lb.period_start <= CAST(SWITCHOFFSET(SYSDATETIMEOFFSET(), '+07:00') AS date)
                  AND lb.period_end > CAST(SWITCHOFFSET(SYSDATETIMEOFFSET(), '+07:00') AS date)
                ORDER BY lb.period_start DESC, lb.period_end DESC, lb.id DESC
            ), fallback_lb AS (
                SELECT TOP 1 lb.id, lb.game_id
                FROM game.leaderboards lb
                INNER JOIN game.games g ON g.id = lb.game_id
                WHERE lb.scope = ?
                  AND g.code = ?
                  AND NOT EXISTS (SELECT 1 FROM active_lb)
                ORDER BY lb.period_start DESC, lb.period_end DESC, lb.id DESC
            ), chosen_lb AS (
                SELECT * FROM active_lb
                UNION ALL
                SELECT * FROM fallback_lb
            )
            SELECT TOP (?) le.user_id,
                   COALESCE(u.username, N'Player') AS username,
                   CAST(le.score AS bigint) AS score,
                   le.rank,
                   g.code,
                   COALESCE(g.name, g.code) AS game_name
            FROM chosen_lb cl
            INNER JOIN game.leaderboard_entries le ON le.leaderboard_id = cl.id
            INNER JOIN game.games g ON g.id = cl.game_id
            LEFT JOIN core.users u ON u.id = le.user_id
            ORDER BY le.rank ASC, le.score DESC, le.user_id ASC
        """).setParameter(1, scope)
            .setParameter(2, gameCode)
            .setParameter(3, scope)
            .setParameter(4, gameCode)
            .setParameter(5, limit)
            .getResultList();

        List<LeaderboardRowDto> out = new ArrayList<>();
        for (Object[] r : rows) {
            LeaderboardRowDto dto = baseRow(r[0], r[1], r[2], r[3], currentUserId);
            dto.setGameCode(toStr(r[4]));
            dto.setGameName(toStr(r[5]));
            dto.setGamesCount(1);
            out.add(dto);
        }
        return out;
    }

    private Map<String, Object> findMyRank(String scope, String gameCode, Long userId) {
        try {
            List<LeaderboardRowDto> rows;
            if (gameCode == null || gameCode.isBlank()) {
                @SuppressWarnings("unchecked")
                List<Object[]> raw = em.createNativeQuery("""
                    WITH active_lbs AS (
                        SELECT lb.id, lb.game_id
                        FROM game.leaderboards lb
                        WHERE lb.scope = ?
                          AND lb.period_start <= CAST(SWITCHOFFSET(SYSDATETIMEOFFSET(), '+07:00') AS date)
                          AND lb.period_end > CAST(SWITCHOFFSET(SYSDATETIMEOFFSET(), '+07:00') AS date)
                    ), fallback_lbs AS (
                        SELECT lb.id, lb.game_id
                        FROM game.leaderboards lb
                        WHERE lb.scope = ?
                          AND NOT EXISTS (SELECT 1 FROM active_lbs)
                          AND lb.period_start = (SELECT MAX(period_start) FROM game.leaderboards WHERE scope = ?)
                    ), chosen_lbs AS (
                        SELECT * FROM active_lbs
                        UNION ALL
                        SELECT * FROM fallback_lbs
                    ), scores AS (
                        SELECT le.user_id,
                               SUM(CAST(le.score AS bigint)) AS score
                        FROM chosen_lbs cl
                        INNER JOIN game.leaderboard_entries le ON le.leaderboard_id = cl.id
                        GROUP BY le.user_id
                    ), ranked AS (
                        SELECT s.user_id,
                               s.score,
                               ROW_NUMBER() OVER (ORDER BY s.score DESC, s.user_id ASC) AS computed_rank
                        FROM scores s
                    )
                    SELECT r.user_id, COALESCE(u.username, N'Player'), r.score, r.computed_rank
                    FROM ranked r
                    LEFT JOIN core.users u ON u.id = r.user_id
                    WHERE r.user_id = ?
                """).setParameter(1, scope)
                    .setParameter(2, scope)
                    .setParameter(3, scope)
                    .setParameter(4, userId)
                    .getResultList();
                rows = toRows(raw, userId);
            } else {
                @SuppressWarnings("unchecked")
                List<Object[]> raw = em.createNativeQuery("""
                    WITH active_lb AS (
                        SELECT TOP 1 lb.id, lb.game_id
                        FROM game.leaderboards lb
                        INNER JOIN game.games g ON g.id = lb.game_id
                        WHERE lb.scope = ?
                          AND g.code = ?
                          AND lb.period_start <= CAST(SWITCHOFFSET(SYSDATETIMEOFFSET(), '+07:00') AS date)
                          AND lb.period_end > CAST(SWITCHOFFSET(SYSDATETIMEOFFSET(), '+07:00') AS date)
                        ORDER BY lb.period_start DESC, lb.period_end DESC, lb.id DESC
                    ), fallback_lb AS (
                        SELECT TOP 1 lb.id, lb.game_id
                        FROM game.leaderboards lb
                        INNER JOIN game.games g ON g.id = lb.game_id
                        WHERE lb.scope = ?
                          AND g.code = ?
                          AND NOT EXISTS (SELECT 1 FROM active_lb)
                        ORDER BY lb.period_start DESC, lb.period_end DESC, lb.id DESC
                    ), chosen_lb AS (
                        SELECT * FROM active_lb
                        UNION ALL
                        SELECT * FROM fallback_lb
                    )
                    SELECT le.user_id, COALESCE(u.username, N'Player'), CAST(le.score AS bigint), le.rank
                    FROM chosen_lb cl
                    INNER JOIN game.leaderboard_entries le ON le.leaderboard_id = cl.id
                    LEFT JOIN core.users u ON u.id = le.user_id
                    WHERE le.user_id = ?
                """).setParameter(1, scope)
                    .setParameter(2, gameCode)
                    .setParameter(3, scope)
                    .setParameter(4, gameCode)
                    .setParameter(5, userId)
                    .getResultList();
                rows = toRows(raw, userId);
            }
            if (rows.isEmpty()) return null;
            LeaderboardRowDto me = rows.get(0);
            Map<String, Object> m = new HashMap<>();
            m.put("rank", me.getRank());
            m.put("score", me.getScore());
            m.put("scoreText", me.getScoreText());
            m.put("username", me.getMaskedUsername());
            return m;
        } catch (Exception ex) {
            return null;
        }
    }

    private List<LeaderboardRowDto> toRows(List<Object[]> raw, Long currentUserId) {
        List<LeaderboardRowDto> out = new ArrayList<>();
        for (Object[] r : raw) {
            out.add(baseRow(r[0], r[1], r[2], r[3], currentUserId));
        }
        return out;
    }

    private Map<String, Object> summary(String scope, String gameCode) {
        Map<String, Object> m = new HashMap<>();
        try {
            String gameJoin = gameCode == null || gameCode.isBlank() ? "" : " INNER JOIN game.games g ON g.id = lb.game_id ";
            String gameFilter = gameCode == null || gameCode.isBlank() ? "" : " AND g.code = ? ";
            Query q = em.createNativeQuery("""
                WITH active_lbs AS (
                    SELECT lb.id
                    FROM game.leaderboards lb
                    """ + gameJoin + """
                    WHERE lb.scope = ?
                      AND lb.period_start <= CAST(SWITCHOFFSET(SYSDATETIMEOFFSET(), '+07:00') AS date)
                      AND lb.period_end > CAST(SWITCHOFFSET(SYSDATETIMEOFFSET(), '+07:00') AS date)
                    """ + gameFilter + """
                ), fallback_lbs AS (
                    SELECT lb.id
                    FROM game.leaderboards lb
                    """ + gameJoin + """
                    WHERE lb.scope = ?
                      AND NOT EXISTS (SELECT 1 FROM active_lbs)
                    """ + gameFilter + """
                      AND lb.period_start = (SELECT MAX(period_start) FROM game.leaderboards WHERE scope = ?)
                ), chosen_lbs AS (
                    SELECT * FROM active_lbs
                    UNION ALL
                    SELECT * FROM fallback_lbs
                )
                SELECT COUNT(DISTINCT le.user_id) AS player_count,
                       COALESCE(MAX(CAST(le.score AS bigint)), 0) AS top_score,
                       COALESCE(SUM(CAST(le.score AS bigint)), 0) AS total_score
                FROM chosen_lbs cl
                INNER JOIN game.leaderboard_entries le ON le.leaderboard_id = cl.id
            """);
            int p = 1;
            q.setParameter(p++, scope);
            if (!gameFilter.isBlank()) q.setParameter(p++, gameCode);
            q.setParameter(p++, scope);
            if (!gameFilter.isBlank()) q.setParameter(p++, gameCode);
            q.setParameter(p, scope);
            Object[] row = (Object[]) q.getSingleResult();
            long playerCount = toLong(row[0]);
            long topScore = toLong(row[1]);
            long totalScore = toLong(row[2]);
            m.put("playerCount", playerCount);
            m.put("playerCountText", formatNumber(playerCount));
            m.put("topScore", topScore);
            m.put("topScoreText", formatNumber(topScore));
            m.put("totalScore", totalScore);
            m.put("totalScoreText", formatNumber(totalScore));
        } catch (Exception ex) {
            m.put("playerCount", 0);
            m.put("playerCountText", "0");
            m.put("topScore", 0);
            m.put("topScoreText", "0");
            m.put("totalScore", 0);
            m.put("totalScoreText", "0");
        }
        return m;
    }

    private LeaderboardRowDto baseRow(Object userIdObj, Object usernameObj, Object scoreObj, Object rankObj, Long currentUserId) {
        LeaderboardRowDto dto = new LeaderboardRowDto();
        Long userId = toLongObj(userIdObj);
        String username = toStr(usernameObj);
        long score = toLong(scoreObj);
        dto.setUserId(userId);
        dto.setUsername(username);
        dto.setMaskedUsername(maskUsername(username));
        dto.setScore(score);
        dto.setScoreText(formatNumber(score));
        dto.setRank(toIntObj(rankObj));
        dto.setCurrentUser(currentUserId != null && userId != null && currentUserId.longValue() == userId.longValue());
        return dto;
    }

    private String normalizeScope(String scope) {
        if (scope == null) return "DAILY";
        String s = scope.trim().toUpperCase(Locale.ROOT);
        return switch (s) {
            case "WEEKLY", "MONTHLY" -> s;
            default -> "DAILY";
        };
    }

    private String normalizeGameCode(String gameCode) {
        if (gameCode == null) return "";
        String s = gameCode.trim().toUpperCase(Locale.ROOT);
        if (!s.matches("[A-Z0-9_]{2,60}")) return "";
        return s;
    }

    private String scopeText(String scope) {
        return switch (scope) {
            case "WEEKLY" -> "This Week";
            case "MONTHLY" -> "This Month";
            default -> "Today";
        };
    }

    private String formatPeriod(LocalDate start, LocalDate end) {
        if (start == null || end == null) return "No ranking period available";
        DateTimeFormatter f = DateTimeFormatter.ofPattern("dd/MM/yyyy");
        return start.format(f) + " - " + end.format(f);
    }

    private String maskUsername(String username) {
        if (username == null || username.isBlank()) return "Player";
        String s = username.trim();
        if (s.length() <= 2) return s.charAt(0) + "*";
        if (s.length() <= 4) return s.charAt(0) + "***" + s.charAt(s.length() - 1);
        return s.substring(0, 2) + "***" + s.substring(s.length() - 2);
    }

    private String formatNumber(long n) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
        DecimalFormat df = new DecimalFormat("#,###", symbols);
        return df.format(Math.max(0, n));
    }

    private String toStr(Object v) { return v == null ? null : String.valueOf(v); }

    private long toLong(Object v) {
        if (v == null) return 0L;
        if (v instanceof Number n) return n.longValue();
        if (v instanceof BigDecimal b) return b.longValue();
        try { return Long.parseLong(String.valueOf(v)); } catch (Exception ex) { return 0L; }
    }

    private Long toLongObj(Object v) { return v == null ? null : toLong(v); }

    private Integer toIntObj(Object v) {
        if (v == null) return null;
        if (v instanceof Number n) return n.intValue();
        try { return Integer.parseInt(String.valueOf(v)); } catch (Exception ex) { return null; }
    }

    private LocalDate toDate(Object v) {
        if (v == null) return null;
        if (v instanceof Date d) return d.toLocalDate();
        if (v instanceof java.util.Date d) return new java.sql.Date(d.getTime()).toLocalDate();
        if (v instanceof Timestamp t) return t.toLocalDateTime().toLocalDate();
        try { return LocalDate.parse(String.valueOf(v).substring(0, 10)); } catch (Exception ex) { return null; }
    }
}