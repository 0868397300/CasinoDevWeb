package sopvn.demo.core.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
public class JackpotService {

    @PersistenceContext
    private EntityManager em;

    @PersistenceContext(unitName = "history")
    private EntityManager historyEm;

    private final TransactionTemplate historyTx;

    // Khi nổ hũ, giữ lại 10% trong pool (carry over)
    private static final BigDecimal DEFAULT_CARRY_OVER_RATE = new BigDecimal("0.10");

    public JackpotService(
            @Qualifier("historyTransactionManager") org.springframework.transaction.PlatformTransactionManager historyTransactionManager
    ) {
        this.historyTx = new TransactionTemplate(historyTransactionManager);
    }

    @Transactional
    public JackpotState contribute(long gameId, long stake) {
        MapRow row = getOrCreatePoolForGame(gameId);
        long pool = row.poolBalance;
        BigDecimal rate = row.contributionRate;

        long contrib = BigDecimal.valueOf(stake)
                .multiply(rate)
                .setScale(0, RoundingMode.FLOOR)
                .longValue();
        if (stake > 0 && rate.compareTo(BigDecimal.ZERO) > 0 && contrib <= 0) {
            contrib = 1L;
        }

        if (contrib > 0) {
            em.createNativeQuery(
                            "UPDATE game.jackpot_pools SET pool_balance = pool_balance + ?, updated_at = SYSUTCDATETIME() WHERE game_id=?")
                    .setParameter(1, contrib)
                    .setParameter(2, gameId)
                    .executeUpdate();
            pool += contrib;
        }
        return new JackpotState(pool, rate, contrib);
    }

    private MapRow getOrCreatePoolForGame(long gameId) {
        try {
            Object[] row = (Object[]) em.createNativeQuery(
                            "SELECT pool_balance, contribution_rate FROM game.jackpot_pools WITH (UPDLOCK, HOLDLOCK) WHERE game_id=?")
                    .setParameter(1, gameId)
                    .getSingleResult();
            long pool = ((Number) row[0]).longValue();
            BigDecimal rate = (BigDecimal) row[1];
            return new MapRow(pool, rate);
        } catch (NoResultException ex) {
            // pool chưa được seed -> tạo mặc định trong CORE DB
            em.createNativeQuery(
                            "INSERT INTO game.jackpot_pools(game_id, pool_balance, contribution_rate) VALUES (?,?,?)")
                    .setParameter(1, gameId)
                    .setParameter(2, 0L)
                    .setParameter(3, new BigDecimal("0.010000"))
                    .executeUpdate();
            return new MapRow(0L, new BigDecimal("0.010000"));
        }
    }

    private record MapRow(long poolBalance, BigDecimal contributionRate) {}

    /**
     * Trả về số tiền jackpot payout và pool còn lại sau reset.
     *
     * Lưu ý datasource:
     * - game.jackpot_pools nằm ở CasinoSimPlatform_Core để giữ pool hiện tại.
     * - game.jackpot_wins nằm ở CasinoSimPlatform_History để lưu lịch sử trúng hũ theo round.
     *
     * Bản cũ insert game.jackpot_wins bằng EntityManager mặc định của Core nên nếu Core không có bảng này
     * sẽ báo: Invalid object name 'game.jackpot_wins'. Bản này ghi lịch sử jackpot qua historyEm.
     */
    @Transactional
    public JackpotWinResult settleJackpotWin(long gameId, long roundId, long userId) {
        MapRow row = getOrCreatePoolForGame(gameId);
        long pool = row.poolBalance;
        if (pool <= 0) {
            return new JackpotWinResult(0L, pool, 0L);
        }

        long carry = BigDecimal.valueOf(pool)
                .multiply(DEFAULT_CARRY_OVER_RATE)
                .setScale(0, RoundingMode.FLOOR)
                .longValue();
        long payout = Math.max(0L, pool - carry);

        em.createNativeQuery(
                        "UPDATE game.jackpot_pools SET pool_balance=?, last_won_at=SYSUTCDATETIME(), updated_at=SYSUTCDATETIME() WHERE game_id=?")
                .setParameter(1, carry)
                .setParameter(2, gameId)
                .executeUpdate();

        if (payout > 0) {
            historyTx.executeWithoutResult(status -> historyEm.createNativeQuery(
                            "INSERT INTO game.jackpot_wins(round_id, user_id, amount) VALUES (?,?,?)")
                    .setParameter(1, roundId)
                    .setParameter(2, userId)
                    .setParameter(3, payout)
                    .executeUpdate());
        }

        return new JackpotWinResult(payout, carry, pool);
    }

    public record JackpotState(long poolBalance, BigDecimal contributionRate, long contributionAmount) {}

    public record JackpotWinResult(long payout, long carryOverPool, long poolBefore) {}
}
