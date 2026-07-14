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
