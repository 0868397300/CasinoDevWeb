package sopvn.demo.client.controller;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import sopvn.demo.core.dto.JackpotDto;
import sopvn.demo.core.dto.JackpotWinDto;
import sopvn.demo.core.repository.HomeRepository;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class JackpotApiController {

    private final HomeRepository repo;

    @PersistenceContext
    private EntityManager em;

    public JackpotApiController(HomeRepository repo) {
        this.repo = repo;
    }

    @GetMapping("/jackpots")
    public Map<String, Object> jackpots() {
        List<JackpotDto> jackpots = repo.findJackpotsByCategoryCode("SLOTS", 12);
        if (jackpots == null) jackpots = List.of();

        long total = 0L;
        for (JackpotDto j : jackpots) {
            if (j == null) continue;
            long balance = j.getPoolBalance() == null ? 0L : j.getPoolBalance();
            total += balance;
            j.setLaunchUrl(resolveLaunchUrl(j.getGameCode()));
            enrichPoolMeta(j);
        }

        Map<String, Object> res = new HashMap<>();
        res.put("jackpots", jackpots);
        res.put("total", total);
        res.put("totalText", formatChip(total));
        res.put("recentWins", recentWins(8));
        res.put("serverTime", LocalDateTime.now());
        return res;
    }

    private void enrichPoolMeta(JackpotDto dto) {
        if (dto == null || dto.getGameId() == null) return;
        try {
            Object[] row = (Object[]) em.createNativeQuery("""
                SELECT TOP 1 contribution_rate, last_won_at
                FROM game.jackpot_pools
                WHERE game_id = ?
            """).setParameter(1, dto.getGameId()).getSingleResult();
            dto.setContributionRate(toBigDecimal(row[0]));
            dto.setLastWonAt(toLdt(row[1]));
        } catch (Exception ignored) {
            // If the game does not have a pool row, keep the default value of 0 to avoid breaking the home page.
            dto.setContributionRate(BigDecimal.ZERO);
        }
    }

    @GetMapping("/jackpots/wins")
    public Map<String, Object> jackpotWins(@RequestParam(value = "page", defaultValue = "1") int page,
                                           @RequestParam(value = "size", defaultValue = "12") int size,
                                           @RequestParam(value = "q", required = false) String keyword,
                                           @RequestParam(value = "gameCode", required = false) String gameCode) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(50, Math.max(6, size));
        int offset = (safePage - 1) * safeSize;

        long total = countWins(keyword, gameCode);
        List<JackpotWinDto> rows = findWins(safeSize, offset, keyword, gameCode);

        Map<String, Object> res = new HashMap<>();
        res.put("rows", rows);
        res.put("page", safePage);
        res.put("size", safeSize);
        res.put("total", total);
        res.put("totalPages", Math.max(1, (int) Math.ceil(total / (double) safeSize)));
        res.put("summary", jackpotWinSummary());
        res.put("serverTime", LocalDateTime.now());
        return res;
    }

    private List<Map<String, Object>> recentWins(int limit) {
        List<JackpotWinDto> wins = findWins(Math.max(1, limit), 0, null, null);
        List<Map<String, Object>> out = new ArrayList<>();
        for (JackpotWinDto w : wins) {
            Map<String, Object> m = new HashMap<>();
            m.put("id", w.getId());
            m.put("amount", w.getAmount());
            m.put("amountText", w.getAmountText());
            m.put("createdAt", w.getCreatedAt());
            m.put("createdAtText", w.getCreatedAtText());
            m.put("username", w.getMaskedUsername());
            m.put("gameName", w.getGameName());
            m.put("gameCode", w.getGameCode());
            m.put("launchUrl", w.getLaunchUrl());
            out.add(m);
        }
        return out;
    }

    private List<JackpotWinDto> findWins(int limit, int offset, String keyword, String gameCode) {
        if (!jackpotWinsTableExists()) return List.of();
        try {
            String where = buildWinWhere(keyword, gameCode);
            @SuppressWarnings("unchecked")
            List<Object[]> rows = em.createNativeQuery("""
                SELECT
                    jw.id,
                    jw.user_id,
                    jw.amount,
                    jw.created_at,
                    COALESCE(u.username, N'Player') AS username,
                    g.id AS game_id,
                    g.code AS game_code,
                    COALESCE(g.name, N'Jackpot') AS game_name,
                    COALESCE(NULLIF(g.thumbnail_url, N''), a.url, N'/client/img/games/default.jpg') AS thumbnail_url,
                    COALESCE(r.name, N'Jackpot pool') AS room_name
                FROM game.jackpot_wins jw
                LEFT JOIN core.users u ON u.id = jw.user_id
                LEFT JOIN game.game_rounds gr ON gr.id = jw.round_id
                LEFT JOIN game.games g ON g.id = gr.game_id
                LEFT JOIN game.game_rooms r ON r.id = gr.room_id
                OUTER APPLY (
                    SELECT TOP 1 ga.url
                    FROM game.game_assets ga
                    WHERE ga.game_id = g.id AND ga.type = N'THUMBNAIL'
                    ORDER BY ga.sort_order ASC, ga.id ASC
                ) a
                """ + where + """
                ORDER BY jw.created_at DESC, jw.id DESC
                OFFSET ? ROWS FETCH NEXT ? ROWS ONLY
            """)
                .setParameter(1, offset)
                .setParameter(2, limit)
                .getResultList();

            List<JackpotWinDto> out = new ArrayList<>();
            for (Object[] r : rows) {
                JackpotWinDto dto = new JackpotWinDto();
                dto.setId(toLongObj(r[0]));
                dto.setUserId(toLongObj(r[1]));
                long amount = toLong(r[2]);
                dto.setAmount(amount);
                dto.setAmountText(formatChip(amount));
                LocalDateTime createdAt = toLdt(r[3]);
                dto.setCreatedAt(createdAt);
                dto.setCreatedAtText(formatTime(createdAt));
                String username = toStr(r[4]);
                dto.setUsername(username);
                dto.setMaskedUsername(maskUsername(username));
                dto.setGameId(toLongObj(r[5]));
                dto.setGameCode(toStr(r[6]));
                dto.setGameName(toStr(r[7]) == null ? "Jackpot" : toStr(r[7]));
                dto.setThumbnailUrl(toStr(r[8]));
                dto.setRoomName(toStr(r[9]));
                dto.setLaunchUrl(resolveLaunchUrl(dto.getGameCode()));
                out.add(dto);
            }
            return out;
        } catch (Exception ex) {
            return List.of();
        }
    }

    private long countWins(String keyword, String gameCode) {
        if (!jackpotWinsTableExists()) return 0L;
        try {
            String where = buildWinWhere(keyword, gameCode);
            Object n = em.createNativeQuery("""
                SELECT COUNT(1)
                FROM game.jackpot_wins jw
                LEFT JOIN core.users u ON u.id = jw.user_id
                LEFT JOIN game.game_rounds gr ON gr.id = jw.round_id
                LEFT JOIN game.games g ON g.id = gr.game_id
                """ + where)
                .getSingleResult();
            return toLong(n);
        } catch (Exception ex) {
            return 0L;
        }
    }

    private String buildWinWhere(String keyword, String gameCode) {
        String q = keyword == null ? "" : keyword.replace("'", "''").trim();
        String code = gameCode == null ? "" : gameCode.replace("'", "''").trim();
        List<String> clauses = new ArrayList<>();
        if (!q.isBlank()) {
            clauses.add("(u.username LIKE N'%" + q + "%' OR g.name LIKE N'%" + q + "%' OR g.code LIKE N'%" + q + "%')");
        }
        if (!code.isBlank()) {
            clauses.add("g.code = N'" + code + "'");
        }
        return clauses.isEmpty() ? "" : " WHERE " + String.join(" AND ", clauses);
    }

    private Map<String, Object> jackpotWinSummary() {
        Map<String, Object> m = new HashMap<>();
        if (!jackpotWinsTableExists()) {
            fillEmptyJackpotSummary(m);
            return m;
        }
        try {
            Object[] row = (Object[]) em.createNativeQuery("""
                SELECT
                    COUNT(1) AS total_wins,
                    COALESCE(SUM(CAST(amount AS bigint)), 0) AS total_amount,
                    COALESCE(MAX(amount), 0) AS biggest_amount,
                    MAX(created_at) AS latest_at
                FROM game.jackpot_wins
            """).getSingleResult();
            long totalWins = toLong(row[0]);
            long totalAmount = toLong(row[1]);
            long biggest = toLong(row[2]);
            LocalDateTime latestAt = toLdt(row[3]);
            m.put("totalWins", totalWins);
            m.put("totalAmount", totalAmount);
            m.put("totalAmountText", formatChip(totalAmount));
            m.put("biggestAmount", biggest);
            m.put("biggestAmountText", formatChip(biggest));
            m.put("latestAt", latestAt);
            m.put("latestAtText", formatTime(latestAt));
        } catch (Exception ex) {
            fillEmptyJackpotSummary(m);
        }
        return m;
    }

    private boolean jackpotWinsTableExists() {
        try {
            Object value = em.createNativeQuery(
                    "SELECT CASE WHEN OBJECT_ID(N'game.jackpot_wins', N'U') IS NULL THEN 0 ELSE 1 END")
                    .getSingleResult();
            return toLong(value) == 1L;
        } catch (Exception ignored) {
            return false;
        }
    }

    private static void fillEmptyJackpotSummary(Map<String, Object> summary) {
        summary.put("totalWins", 0L);
        summary.put("totalAmount", 0L);
        summary.put("totalAmountText", "0");
        summary.put("biggestAmount", 0L);
        summary.put("biggestAmountText", "0");
        summary.put("latestAt", null);
        summary.put("latestAtText", "Not available");
    }

    private String resolveLaunchUrl(String code) {
        if (code == null || code.isBlank()) return "/";
        return switch (code) {
            case "HILO_DT_01" -> "/gamedt/hilo";
            case "PLINKO_DT_01" -> "/gamedt/plinko";
            case "MINES_DT_01" -> "/gamedt/mines";
            case "JEWEL_DT_01" -> "/gamedt/jewel";
            default -> "/games/" + code + "/play";
        };
    }

    private static String formatChip(long n) {
        return String.format("%,d", Math.max(0L, n));
    }

    private static String maskUsername(String username) {
        if (username == null || username.isBlank()) return "Player";
        String u = username.trim();
        if (u.length() <= 2) return u.charAt(0) + "***";
        if (u.length() <= 5) return u.charAt(0) + "***" + u.charAt(u.length() - 1);
        return u.substring(0, 2) + "***" + u.substring(u.length() - 2);
    }

    private static String toStr(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private static Long toLongObj(Object o) {
        if (o == null) return null;
        if (o instanceof Number n) return n.longValue();
        try { return Long.parseLong(String.valueOf(o)); } catch (Exception e) { return null; }
    }

    private static String formatTime(LocalDateTime t) {
        if (t == null) return "Not available";
        return t.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"));
    }

    private static long toLong(Object o) {
        if (o == null) return 0L;
        if (o instanceof Number n) return n.longValue();
        try { return Long.parseLong(String.valueOf(o)); } catch (Exception e) { return 0L; }
    }

    private static BigDecimal toBigDecimal(Object o) {
        if (o == null) return BigDecimal.ZERO;
        if (o instanceof BigDecimal b) return b;
        if (o instanceof Number n) return BigDecimal.valueOf(n.doubleValue());
        try { return new BigDecimal(String.valueOf(o)); } catch (Exception e) { return BigDecimal.ZERO; }
    }

    private static LocalDateTime toLdt(Object o) {
        if (o == null) return null;
        if (o instanceof LocalDateTime ldt) return ldt;
        if (o instanceof Timestamp ts) return ts.toLocalDateTime();
        if (o instanceof java.util.Date d) return new Timestamp(d.getTime()).toLocalDateTime();
        return null;
    }
}