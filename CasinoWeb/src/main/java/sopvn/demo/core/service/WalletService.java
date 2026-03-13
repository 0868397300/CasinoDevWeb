package sopvn.demo.core.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.ParameterMode;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.StoredProcedureQuery;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    @Transactional(readOnly = true)
    public long getAvailableBalance(long walletId) {
        Object v = em.createNativeQuery("SELECT available_balance FROM wallet.wallets WHERE id = ?")
                .setParameter(1, walletId)
                .getSingleResult();
        return v == null ? 0L : ((Number) v).longValue();
    }

    @Transactional
    public void debit(long walletId, String type, long amount, String refType, long refId, String idempotencyKey) {
        applyLedger(walletId, type, "DEBIT", amount, refType, refId, idempotencyKey);
    }

    @Transactional
    public void credit(long walletId, String type, long amount, String refType, long refId, String idempotencyKey) {
        applyLedger(walletId, type, "CREDIT", amount, refType, refId, idempotencyKey);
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
