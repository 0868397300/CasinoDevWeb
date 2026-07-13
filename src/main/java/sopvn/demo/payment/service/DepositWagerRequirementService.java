package sopvn.demo.payment.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Tính doanh số cược 1x cho CHIP nhận từ từng đơn nạp thành công.
 *
 * Không dùng tổng cược toàn thời gian một cách đơn giản vì như vậy cược cũ có thể
 * được dùng để mở khóa một lần nạp mới. Thay vào đó hệ thống ghép dòng thời gian:
 * đơn nạp tạo nghĩa vụ cược, các cược phát sinh sau đó mới được trừ vào nghĩa vụ
 * đang mở. Phần cược vượt quá nghĩa vụ hiện tại không được để dành cho lần nạp sau.
 */
@Service
public class DepositWagerRequirementService {

    @PersistenceContext(unitName = "core")
    private EntityManager coreEm;

    @PersistenceContext(unitName = "history")
    private EntityManager historyEm;

    @Transactional(readOnly = true)
    public WagerProgress calculate(long userId) {
        List<TimelineEvent> deposits = loadSuccessfulDeposits(userId);
        if (deposits.isEmpty()) {
            return WagerProgress.none();
        }

        LocalDateTime firstDepositAt = deposits.get(0).occurredAt();
        List<TimelineEvent> bets = loadValidBets(userId, firstDepositAt);

        List<TimelineEvent> timeline = new ArrayList<>(deposits.size() + bets.size());
        timeline.addAll(deposits);
        timeline.addAll(bets);
        timeline.sort(Comparator
                .comparing(TimelineEvent::occurredAt)
                // Nếu trùng thời điểm, ghi nhận tiền nạp trước rồi mới tính cược.
                .thenComparing(event -> event.type() == EventType.DEPOSIT ? 0 : 1)
                .thenComparingLong(TimelineEvent::sequence));

        long cycleRequired = 0L;
        long cycleRemaining = 0L;

        for (TimelineEvent event : timeline) {
            if (event.amount() <= 0L) {
                continue;
            }

            if (event.type() == EventType.DEPOSIT) {
                // Nghĩa vụ trước đã hoàn tất: bắt đầu chu kỳ mới, không mang cược dư sang.
                if (cycleRemaining <= 0L) {
                    cycleRequired = 0L;
                    cycleRemaining = 0L;
                }
                cycleRequired = safeAdd(cycleRequired, event.amount());
                cycleRemaining = safeAdd(cycleRemaining, event.amount());
                continue;
            }

            if (cycleRemaining > 0L) {
                cycleRemaining = Math.max(0L, cycleRemaining - event.amount());
            }
        }

        if (cycleRemaining <= 0L) {
            return WagerProgress.none();
        }

        long current = Math.max(0L, cycleRequired - cycleRemaining);
        return new WagerProgress(cycleRequired, current, cycleRemaining, false);
    }

    @SuppressWarnings("unchecked")
    private List<TimelineEvent> loadSuccessfulDeposits(long userId) {
        List<Object[]> rows = coreEm.createNativeQuery("""
                SELECT d.id,
                       COALESCE(d.completed_at, d.created_at) AS occurred_at,
                       COALESCE(
                           (
                               SELECT TOP 1 le.amount
                               FROM wallet.wallet_ledger_entries le
                               WHERE le.ref_type = N'DEPOSIT_ORDER'
                                 AND le.ref_id = d.id
                                 AND le.type = N'DEPOSIT'
                                 AND le.direction = N'CREDIT'
                               ORDER BY le.id ASC
                           ),
                           CASE
                               WHEN p.id IS NOT NULL
                                   THEN ISNULL(p.chip_amount, 0) + ISNULL(p.bonus_chip, 0)
                               ELSE CONVERT(BIGINT, FLOOR(d.amount / 1000))
                           END
                       ) AS required_chip
                FROM payment.deposit_orders d
                LEFT JOIN payment.deposit_packages p ON p.id = d.package_id
                WHERE d.user_id = ?
                  AND d.status = N'SUCCESS'
                ORDER BY COALESCE(d.completed_at, d.created_at), d.id
                """)
                .setParameter(1, userId)
                .getResultList();

        List<TimelineEvent> result = new ArrayList<>(rows.size());
        for (Object[] row : rows) {
            LocalDateTime at = toLocalDateTime(row[1]);
            long amount = toLong(row[2]);
            if (at != null && amount > 0L) {
                result.add(new TimelineEvent(EventType.DEPOSIT, at, amount, toLong(row[0])));
            }
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private List<TimelineEvent> loadValidBets(long userId, LocalDateTime fromAt) {
        try {
            List<Object[]> rows = historyEm.createNativeQuery("""
                    SELECT id, placed_at, total_stake
                    FROM game.bets
                    WHERE user_id = ?
                      AND placed_at >= ?
                      AND status IN (N'PLACED', N'SETTLED')
                      AND total_stake > 0
                    ORDER BY placed_at, id
                    """)
                    .setParameter(1, userId)
                    .setParameter(2, Timestamp.valueOf(fromAt))
                    .getResultList();

            List<TimelineEvent> result = new ArrayList<>(rows.size());
            for (Object[] row : rows) {
                LocalDateTime at = toLocalDateTime(row[1]);
                long amount = toLong(row[2]);
                if (at != null && amount > 0L) {
                    result.add(new TimelineEvent(EventType.BET, at, amount, toLong(row[0])));
                }
            }
            return result;
        } catch (Exception ex) {
            // Không đoán là đã đủ cược khi History DB lỗi. Trả danh sách rỗng để khóa rút an toàn.
            return List.of();
        }
    }

    private long safeAdd(long left, long right) {
        if (right > 0L && left > Long.MAX_VALUE - right) {
            return Long.MAX_VALUE;
        }
        return left + right;
    }

    private long toLong(Object value) {
        return value instanceof Number number ? number.longValue() : 0L;
    }

    private LocalDateTime toLocalDateTime(Object value) {
        if (value instanceof LocalDateTime localDateTime) {
            return localDateTime;
        }
        if (value instanceof Timestamp timestamp) {
            return timestamp.toLocalDateTime();
        }
        return null;
    }

    private enum EventType {
        DEPOSIT,
        BET
    }

    private record TimelineEvent(EventType type,
                                 LocalDateTime occurredAt,
                                 long amount,
                                 long sequence) {
    }

    public record WagerProgress(long required,
                                long current,
                                long remaining,
                                boolean completed) {
        public static WagerProgress none() {
            return new WagerProgress(0L, 0L, 0L, true);
        }
    }
}
