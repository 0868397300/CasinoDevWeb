package sopvn.demo.core.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.ParameterMode;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.StoredProcedureQuery;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Wallet operations using JPA (native SQL + stored procedures).
 *
 * NOTE: This project uses SQL Server stored procedures for atomic balance updates.
 */
@Service
public class WalletService {

    @PersistenceContext
    private EntityManager em;

    @Transactional
    public long ensureWallet(long userId) {
        Long id = findChipWalletId(userId);
        if (id != null) return id;

        // create via stored procedure (idempotent)
        StoredProcedureQuery sp = em.createStoredProcedureQuery("wallet.sp_wallet_create_for_user");
        sp.registerStoredProcedureParameter("UserId", Long.class, ParameterMode.IN);
        sp.setParameter("UserId", userId);
        sp.execute();

        Long id2 = findChipWalletId(userId);
        if (id2 == null) throw new IllegalStateException("Failed to create wallet for user " + userId);
        return id2;
    }

    public record WalletBalanceBreakdown(long availableBalance, long heldBalance, long totalBalance) {
    }

    /**
     * Snapshot đầy đủ của đúng một ví CHIP. Mobile và Website cùng đọc từ
     * wallet.wallets nên số dư luôn dùng chung một nguồn dữ liệu.
     */
    public record WalletHoldDetails(
            long id,
            String holdType,
            long amount,
            String status,
            String refType,
            long refId,
            LocalDateTime createdAt,
            LocalDateTime releasedAt
    ) {
    }


    public record WalletLedgerDetails(
            long id, String type, String direction, long amount,
            String refType, long refId, LocalDateTime createdAt,
            long balanceBefore, long balanceAfter
    ) {}

    public record WalletLedgerPage(
            List<WalletLedgerDetails> entries, int page, int size,
            long totalElements, int totalPages, boolean last
    ) {}

    public record WalletDetails(
            long walletId,
            long userId,
            String currencyCode,
            long availableBalance,
            long heldBalance,
            long totalBalance,
            LocalDateTime updatedAt
    ) {
    }

    @Transactional(readOnly = true)
    public long getAvailableBalance(long walletId) {
        return getBalanceBreakdown(walletId).availableBalance();
    }

    @Transactional(readOnly = true)
    public WalletBalanceBreakdown getBalanceBreakdown(long walletId) {
        Object row = em.createNativeQuery("""
                        SELECT
                            COALESCE(available_balance, 0) AS available_balance,
                            COALESCE(held_balance, 0) AS held_balance
                        FROM wallet.wallets
                        WHERE id = ?
                        """)
                .setParameter(1, walletId)
                .getSingleResult();

        Object[] values = (Object[]) row;
        long available = toLong(values[0]);
        long held = toLong(values[1]);
        return new WalletBalanceBreakdown(available, held, available + held);
    }


    @Transactional(readOnly = true)
    public WalletDetails getWalletDetails(long walletId) {
        Object row = em.createNativeQuery("""
                        SELECT
                            id,
                            user_id,
                            currency_code,
                            COALESCE(available_balance, 0) AS available_balance,
                            COALESCE(held_balance, 0) AS held_balance,
                            updated_at
                        FROM wallet.wallets
                        WHERE id = ?
                        """)
                .setParameter(1, walletId)
                .getSingleResult();

        Object[] values = (Object[]) row;
        long available = toLong(values[3]);
        long held = toLong(values[4]);
        return new WalletDetails(
                toLong(values[0]),
                toLong(values[1]),
                values[2] == null ? "CHIP" : values[2].toString(),
                available,
                held,
                available + held,
                toLocalDateTime(values[5])
        );
    }


    @Transactional(readOnly = true)
    public List<WalletHoldDetails> getWalletHolds(long walletId) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = em.createNativeQuery("""
                        SELECT id, hold_type, amount, status, ref_type, ref_id, created_at, released_at
                        FROM wallet.wallet_holds
                        WHERE wallet_id = ?
                        ORDER BY CASE WHEN status IN (N'ACTIVE', N'HELD', N'PENDING') THEN 0 ELSE 1 END,
                                 created_at DESC, id DESC
                        """)
                .setParameter(1, walletId)
                .getResultList();

        return rows.stream().map(values -> new WalletHoldDetails(
                toLong(values[0]),
                values[1] == null ? "OTHER" : values[1].toString(),
                toLong(values[2]),
                values[3] == null ? "UNKNOWN" : values[3].toString(),
                values[4] == null ? "UNKNOWN" : values[4].toString(),
                toLong(values[5]),
                toLocalDateTime(values[6]),
                toLocalDateTime(values[7])
        )).toList();
    }


    @Transactional(readOnly = true)
    public WalletLedgerPage getWalletLedger(long walletId, int requestedPage, int requestedSize,
                                             String keyword, String direction, String source,
                                             String dateFrom, String dateTo) {
        int page = Math.max(requestedPage, 0);
        int size = Math.min(Math.max(requestedSize, 1), 50);
        String q = keyword == null ? "" : keyword.trim().toUpperCase();
        String dir = direction == null ? "" : direction.trim().toUpperCase();
        String src = source == null ? "" : source.trim().toUpperCase();
        String from = dateFrom == null ? "" : dateFrom.trim();
        String to = dateTo == null ? "" : dateTo.trim();

        String where = """
                WHERE wallet_id = :walletId
                  AND (:direction = '' OR direction = :direction)
                  AND (:dateFrom = '' OR CONVERT(date, created_at) >= TRY_CONVERT(date, :dateFrom))
                  AND (:dateTo = '' OR CONVERT(date, created_at) <= TRY_CONVERT(date, :dateTo))
                  AND (:source IN ('', 'ALL', 'WALLET')
                       OR (:source = 'DEPOSIT' AND (type LIKE '%DEPOSIT%' OR ref_type LIKE '%DEPOSIT%'))
                       OR (:source = 'WITHDRAW' AND (type LIKE '%WITHDRAW%' OR ref_type LIKE '%WITHDRAW%'))
                       OR (:source = 'REFUND' AND (type = 'REFUND' OR ref_type LIKE '%REFUND%'))
                       OR (:source = 'ADJUSTMENT' AND (type IN ('ADMIN_ADJUST','ADJUSTMENT') OR ref_type LIKE '%ADJUST%'))
                       OR (:source = 'GAME' AND (type IN ('BET','WAGER','WIN','PAYOUT') OR ref_type IN ('GAME_ROUND','ROUND','BET','BET_ORDER')))
                       OR (:source = 'PROMOTION' AND (type IN ('BONUS','PROMOTION') OR ref_type LIKE '%PROMO%'))
                       OR (:source = 'OTHER' AND NOT (
                            type LIKE '%DEPOSIT%' OR ref_type LIKE '%DEPOSIT%' OR
                            type LIKE '%WITHDRAW%' OR ref_type LIKE '%WITHDRAW%' OR
                            type IN ('BET','WAGER','WIN','PAYOUT','REFUND','BONUS','PROMOTION','ADMIN_ADJUST','ADJUSTMENT') OR
                            ref_type IN ('GAME_ROUND','ROUND','BET','BET_ORDER') OR ref_type LIKE '%PROMO%' OR ref_type LIKE '%ADJUST%')))
                  AND (:keyword = ''
                       OR UPPER(type) LIKE '%' + :keyword + '%'
                       OR UPPER(direction) LIKE '%' + :keyword + '%'
                       OR UPPER(ref_type) LIKE '%' + :keyword + '%'
                       OR CAST(amount AS varchar(30)) LIKE '%' + :keyword + '%'
                       OR CAST(ref_id AS varchar(30)) LIKE '%' + :keyword + '%'
                       OR (:keyword IN ('NAP','NẠP','NAP CHIP','NẠP CHIP') AND (type LIKE '%DEPOSIT%' OR ref_type LIKE '%DEPOSIT%'))
                       OR (:keyword IN ('RUT','RÚT','RUT CHIP','RÚT CHIP') AND (type LIKE '%WITHDRAW%' OR ref_type LIKE '%WITHDRAW%'))
                       OR (:keyword IN ('THANG','THẮNG','THANG CUOC','THẮNG CƯỢC') AND type IN ('WIN','PAYOUT'))
                       OR (:keyword IN ('CUOC','CƯỢC','DAT CUOC','ĐẶT CƯỢC') AND type IN ('BET','WAGER')))
                """;

        var countQuery = em.createNativeQuery("SELECT COUNT(*) FROM wallet.wallet_ledger_entries " + where)
                .setParameter("walletId", walletId)
                .setParameter("direction", dir)
                .setParameter("source", src)
                .setParameter("dateFrom", from)
                .setParameter("dateTo", to)
                .setParameter("keyword", q);
        long total = toLong(countQuery.getSingleResult());

        String ledgerRowsSql;
        if (hasLedgerBalanceSnapshotColumns()) {
            ledgerRowsSql = """
                    SELECT id, type, direction, amount, ref_type, ref_id, created_at,
                           balance_before, balance_after
                    FROM wallet.wallet_ledger_entries
                    """ + where;
        } else {
            // Tương thích database chưa chạy patch balance_before/balance_after:
            // tính snapshot từ toàn bộ ledger của ví, không để API lịch sử bị lỗi 500.
            ledgerRowsSql = """
                    WITH ledger_running AS (
                        SELECT e.id, e.wallet_id, e.type, e.direction, e.amount,
                               e.ref_type, e.ref_id, e.created_at,
                               CASE
                                   WHEN UPPER(e.direction) = 'CREDIT' THEN e.amount
                                   WHEN UPPER(e.direction) = 'DEBIT' THEN -e.amount
                                   ELSE 0
                               END AS delta,
                               COALESCE(
                                   SUM(CASE
                                           WHEN UPPER(e.direction) = 'CREDIT' THEN e.amount
                                           WHEN UPPER(e.direction) = 'DEBIT' THEN -e.amount
                                           ELSE 0
                                       END) OVER (
                                           PARTITION BY e.wallet_id
                                           ORDER BY e.created_at DESC, e.id DESC
                                           ROWS BETWEEN UNBOUNDED PRECEDING AND 1 PRECEDING
                                       ),
                                   0
                               ) AS newer_delta
                        FROM wallet.wallet_ledger_entries e
                        WHERE e.wallet_id = :walletId
                    ), ledger_snapshot AS (
                        SELECT r.id, r.wallet_id, r.type, r.direction, r.amount,
                               r.ref_type, r.ref_id, r.created_at,
                               w.available_balance - r.newer_delta - r.delta AS balance_before,
                               w.available_balance - r.newer_delta AS balance_after
                        FROM ledger_running r
                        INNER JOIN wallet.wallets w ON w.id = r.wallet_id
                    )
                    SELECT id, type, direction, amount, ref_type, ref_id, created_at,
                           balance_before, balance_after
                    FROM ledger_snapshot
                    """ + where;
        }

        @SuppressWarnings("unchecked")
        List<Object[]> rows = em.createNativeQuery(
                        ledgerRowsSql
                                + " ORDER BY created_at DESC, id DESC"
                                + " OFFSET :offset ROWS FETCH NEXT :size ROWS ONLY")
                .setParameter("walletId", walletId)
                .setParameter("direction", dir)
                .setParameter("source", src)
                .setParameter("dateFrom", from)
                .setParameter("dateTo", to)
                .setParameter("keyword", q)
                .setParameter("offset", page * size)
                .setParameter("size", size)
                .getResultList();

        List<WalletLedgerDetails> entries = rows.stream().map(v -> new WalletLedgerDetails(
                toLong(v[0]), v[1] == null ? "OTHER" : v[1].toString(),
                v[2] == null ? "UNKNOWN" : v[2].toString(), toLong(v[3]),
                v[4] == null ? "UNKNOWN" : v[4].toString(), toLong(v[5]),
                toLocalDateTime(v[6]), toLong(v[7]), toLong(v[8])
        )).toList();
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / size);
        return new WalletLedgerPage(entries, page, size, total, totalPages, page + 1 >= totalPages);
    }


    private boolean hasLedgerBalanceSnapshotColumns() {
        Object value = em.createNativeQuery("""
                SELECT CASE
                    WHEN COL_LENGTH(N'wallet.wallet_ledger_entries', N'balance_before') IS NOT NULL
                     AND COL_LENGTH(N'wallet.wallet_ledger_entries', N'balance_after') IS NOT NULL
                    THEN 1 ELSE 0
                END
                """).getSingleResult();
        return toLong(value) == 1L;
    }

    @Transactional
    public void debit(long walletId, String type, long amount, String refType, long refId, String idempotencyKey) {
        applyLedger(walletId, type, "DEBIT", amount, refType, refId, idempotencyKey);
    }

    @Transactional
    public void credit(long walletId, String type, long amount, String refType, long refId, String idempotencyKey) {
        applyLedger(walletId, type, "CREDIT", amount, refType, refId, idempotencyKey);
    }

    private long toLong(Object value) {
        return value == null ? 0L : ((Number) value).longValue();
    }

    private LocalDateTime toLocalDateTime(Object value) {
        if (value == null) return null;
        if (value instanceof LocalDateTime localDateTime) return localDateTime;
        if (value instanceof Timestamp timestamp) return timestamp.toLocalDateTime();
        throw new IllegalStateException("Unsupported wallet updated_at value: " + value.getClass().getName());
    }

    private Long findChipWalletId(long userId) {
        try {
            Object v = em.createNativeQuery(
                            "SELECT TOP 1 id FROM wallet.wallets WHERE user_id = ? AND currency_code = N'CHIP'")
                    .setParameter(1, userId)
                    .getSingleResult();
            return v == null ? null : ((Number) v).longValue();
        } catch (NoResultException ex) {
            return null;
        }
    }

    private void applyLedger(long walletId,
                             String type,
                             String direction,
                             long amount,
                             String refType,
                             long refId,
                             String idempotencyKey) {
        StoredProcedureQuery sp = em.createStoredProcedureQuery("wallet.sp_wallet_apply_ledger");
        sp.registerStoredProcedureParameter("WalletId", Long.class, ParameterMode.IN);
        sp.registerStoredProcedureParameter("Type", String.class, ParameterMode.IN);
        sp.registerStoredProcedureParameter("Direction", String.class, ParameterMode.IN);
        sp.registerStoredProcedureParameter("Amount", Long.class, ParameterMode.IN);
        sp.registerStoredProcedureParameter("RefType", String.class, ParameterMode.IN);
        sp.registerStoredProcedureParameter("RefId", Long.class, ParameterMode.IN);
        sp.registerStoredProcedureParameter("IdempotencyKey", String.class, ParameterMode.IN);

        sp.setParameter("WalletId", walletId);
        sp.setParameter("Type", type);
        sp.setParameter("Direction", direction);
        sp.setParameter("Amount", amount);
        sp.setParameter("RefType", refType);
        sp.setParameter("RefId", refId);
        sp.setParameter("IdempotencyKey", idempotencyKey);
        sp.execute();
    }
}
