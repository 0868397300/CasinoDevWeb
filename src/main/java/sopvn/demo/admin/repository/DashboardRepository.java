package sopvn.demo.admin.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.*;

@Repository
public class DashboardRepository {

    private final JdbcTemplate jdbc;

    // TODO: đổi cho khớp CasinoSimPlatform.sql
    private static final String T_USERS = "core.users";
    private static final String T_WALLETS = "wallet.wallets";
    private static final String T_GAMES = "game.games";
    private static final String T_ROUNDS = "game.game_rounds";
    private static final String T_DEPOSITS = "payment.deposits";
    private static final String T_WITHDRAWALS = "payment.withdrawals";
    private static final String T_BETS = "game.bets"; // nếu có

    public DashboardRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public long count(String table) {
        String sql = "SELECT COUNT(1) FROM " + table;
        return jdbc.queryForObject(sql, Long.class);
    }

    public long countToday(String table, String createdAtColumn) {
        String sql = """
            SELECT COUNT(1)
            FROM %s
            WHERE CAST(%s AS DATE) = CAST(GETDATE() AS DATE)
        """.formatted(table, createdAtColumn);
        return jdbc.queryForObject(sql, Long.class);
    }

    public double sumToday(String table, String amountColumn, String createdAtColumn) {
        String sql = """
            SELECT COALESCE(SUM(CAST(%s AS FLOAT)), 0)
            FROM %s
            WHERE CAST(%s AS DATE) = CAST(GETDATE() AS DATE)
        """.formatted(amountColumn, table, createdAtColumn);
        return jdbc.queryForObject(sql, Double.class);
    }

    public Map<String, Object> loadStats() {
        Map<String, Object> m = new HashMap<>();

        // Các count tổng
        m.put("totalUsers", safeCount(T_USERS));
        m.put("totalWallets", safeCount(T_WALLETS));
        m.put("totalGames", safeCount(T_GAMES));
        m.put("totalRounds", safeCount(T_ROUNDS));
        m.put("depositsCount", safeCount(T_DEPOSITS));
        m.put("withdrawalsCount", safeCount(T_WITHDRAWALS));

        // Hôm nay (đổi cột created_at cho đúng)
        m.put("roundsToday", safeCountToday(T_ROUNDS, "created_at"));

        // Tổng cược hôm nay (đổi bảng/cột nếu khác)
        m.put("betSumToday", safeSumToday(T_BETS, "bet_amount", "created_at"));

        return m;
    }

    public List<Map<String, Object>> recentActivities() {
        // TODO: đổi bảng log/hành động theo DB của bạn (admin.audit_logs / core.activity_logs...)
        // Fallback: lấy 10 vòng chơi mới nhất
        String sql = """
            SELECT TOP 10
              round_id,
              game_code,
              status,
              created_at
            FROM %s
            ORDER BY created_at DESC
        """.formatted(T_ROUNDS);

        try {
            return jdbc.queryForList(sql);
        } catch (Exception ex) {
            return List.of();
        }
    }

    private long safeCount(String table) {
        try { return count(table); } catch (Exception ex) { return 0; }
    }

    private long safeCountToday(String table, String col) {
        try { return countToday(table, col); } catch (Exception ex) { return 0; }
    }

    private double safeSumToday(String table, String amount, String col) {
        try { return sumToday(table, amount, col); } catch (Exception ex) { return 0; }
    }
}
