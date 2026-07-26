package sopvn.demo.promo.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Đọc dữ liệu cược đã chốt từ History DB để tính hoàn tiền theo thua ròng.
 * Tách riêng repository giúp truy vấn luôn chạy bằng historyTransactionManager,
 * tránh bị nuốt lỗi khi service đang ở transaction của Core DB.
 */
@Repository
public class CashbackHistoryRepository {

    @PersistenceContext(unitName = "history")
    private EntityManager historyEm;

    public record SettledGameStat(long gameId, long turnover, long payout, long netLoss) {}

    @Transactional(transactionManager = "historyTransactionManager", readOnly = true)
    public List<SettledGameStat> loadSettledGameStats(
            long userId,
            LocalDateTime periodStartUtc,
            LocalDateTime periodEndUtc
    ) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = historyEm.createNativeQuery("""
                SELECT r.game_id,
                       ISNULL(SUM(CASE
                           WHEN ISNULL(b.total_stake, 0) > 0 THEN b.total_stake
                           ELSE ISNULL(items.total_item_stake, 0)
                       END), 0) AS turnover,
                       ISNULL(SUM(ISNULL(items.total_payout, 0)), 0) AS payout
                FROM game.bets b
                JOIN game.game_rounds r ON r.id = b.round_id
                OUTER APPLY (
                    SELECT ISNULL(SUM(ISNULL(i.stake, 0)), 0) AS total_item_stake,
                           ISNULL(SUM(ISNULL(i.payout, 0)), 0) AS total_payout,
                           SUM(CASE
                               WHEN UPPER(ISNULL(i.result_status, N'')) IN
                                    (N'WIN', N'LOSE', N'PUSH', N'REFUND', N'SETTLED')
                               THEN 1 ELSE 0
                           END) AS finalized_items
                    FROM game.bet_items i
                    WHERE i.bet_id = b.id
                ) items
                WHERE b.user_id = ?
                  AND UPPER(ISNULL(b.status, N'')) NOT IN
                      (N'CANCELED', N'CANCELLED', N'VOID', N'REJECTED')
                  AND (
                      UPPER(ISNULL(b.status, N'')) = N'SETTLED'
                      OR b.settled_at IS NOT NULL
                      OR ISNULL(items.finalized_items, 0) > 0
                  )
                  AND COALESCE(b.settled_at, b.placed_at) >= ?
                  AND COALESCE(b.settled_at, b.placed_at) < ?
                GROUP BY r.game_id
                ORDER BY r.game_id
                """)
                .setParameter(1, userId)
                .setParameter(2, Timestamp.valueOf(periodStartUtc))
                .setParameter(3, Timestamp.valueOf(periodEndUtc))
                .getResultList();

        List<SettledGameStat> result = new ArrayList<>();
        for (Object[] row : rows) {
            long gameId = toLong(row[0]);
            long turnover = Math.max(0L, toLong(row[1]));
            long payout = Math.max(0L, toLong(row[2]));
            if (gameId <= 0L || turnover <= 0L) {
                continue;
            }
            result.add(new SettledGameStat(
                    gameId,
                    turnover,
                    payout,
                    Math.max(0L, turnover - payout)
            ));
        }
        return result;
    }

    @Transactional(transactionManager = "historyTransactionManager", readOnly = true)
    public boolean isAvailable() {
        historyEm.createNativeQuery("SELECT TOP 1 1 FROM game.bets").getResultList();
        historyEm.createNativeQuery("SELECT TOP 1 1 FROM game.bet_items").getResultList();
        return true;
    }

    private long toLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return value == null ? 0L : Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException ex) {
            return 0L;
        }
    }
}
