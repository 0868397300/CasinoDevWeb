package sopvn.demo.core.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
public class JackpotService {

    private final JdbcTemplate jdbc;

    // Khi nổ hũ, giữ lại 10% trong pool (carry over)
    private static final BigDecimal DEFAULT_CARRY_OVER_RATE = new BigDecimal("0.10");

    public JackpotService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public JackpotState contribute(long gameId, long stake) {
        MapRow row = getOrCreatePoolForGame(gameId);
        long pool = row.poolBalance;
        BigDecimal rate = row.contributionRate;

        long contrib = BigDecimal.valueOf(stake)
            .multiply(rate)
            .setScale(0, RoundingMode.FLOOR)
            .longValue();
        if (stake > 0 && rate.compareTo(BigDecimal.ZERO) > 0 && contrib <= 0) contrib = 1L;

        if (contrib > 0) {
            jdbc.update(
                "UPDATE game.jackpot_pools SET pool_balance = pool_balance + ?, updated_at = SYSUTCDATETIME() WHERE game_id=?",
                contrib,
                gameId
            );
            pool += contrib;
        }

        return new JackpotState(pool, rate, contrib);
    }

    private MapRow getOrCreatePoolForGame(long gameId) {
        try {
            var row = jdbc.queryForMap(
                "SELECT pool_balance, contribution_rate FROM game.jackpot_pools WITH (UPDLOCK, HOLDLOCK) WHERE game_id=?",
                gameId
            );
            long pool = ((Number) row.get("pool_balance")).longValue();
            BigDecimal rate = (BigDecimal) row.get("contribution_rate");
            return new MapRow(pool, rate);
        } catch (Exception ex) {
            // pool chưa được seed -> tạo mặc định
            jdbc.update(
                "INSERT INTO game.jackpot_pools(game_id, pool_balance, contribution_rate) VALUES (?,?,?)",
                gameId, 0L, new BigDecimal("0.010000")
            );
            return new MapRow(0L, new BigDecimal("0.010000"));
        }
    }

    private static class MapRow {
        final long poolBalance;
        final BigDecimal contributionRate;
        MapRow(long poolBalance, BigDecimal contributionRate) {
            this.poolBalance = poolBalance;
            this.contributionRate = contributionRate;
        }
    }

    /**
     * Trả về số tiền jackpot payout và pool còn lại sau reset.
     */
    public JackpotWinResult settleJackpotWin(long gameId, long roundId, long userId) {
        MapRow row = getOrCreatePoolForGame(gameId);
        long pool = row.poolBalance;
        if (pool <= 0) return new JackpotWinResult(0L, pool, 0L);

        long carry = BigDecimal.valueOf(pool)
            .multiply(DEFAULT_CARRY_OVER_RATE)
            .setScale(0, RoundingMode.FLOOR)
            .longValue();
        long payout = Math.max(0L, pool - carry);

        // Reset pool + log win
        jdbc.update(
            "UPDATE game.jackpot_pools SET pool_balance=?, last_won_at=SYSUTCDATETIME(), updated_at=SYSUTCDATETIME() WHERE game_id=?",
            carry,
            gameId
        );
        if (payout > 0) {
            jdbc.update(
                "INSERT INTO game.jackpot_wins(round_id, user_id, amount) VALUES (?,?,?)",
                roundId,
                userId,
                payout
            );
        }
        return new JackpotWinResult(payout, carry, pool);
    }

    public record JackpotState(long poolBalance, BigDecimal contributionRate, long contributionAmount) {}
    public record JackpotWinResult(long payout, long carryOverPool, long poolBefore) {}
}
