package sopvn.demo.game.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.ParameterMode;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.StoredProcedureQuery;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import sopvn.demo.game.dto.GameInfo;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * NOTE: Kept the class name for compatibility with existing services, but the implementation
 * is now JPA-based (native SQL + stored procedures).
 */
@Repository
public class GameJdbcRepository {

    @PersistenceContext
    private EntityManager em;

    /**
     * History DB entity manager (configured in HistoryDbConfig)
     */
    @PersistenceContext(unitName = "history")
    private EntityManager historyEm;

    private final TransactionTemplate historyTx;

    public GameJdbcRepository(@Qualifier("historyTransactionManager") org.springframework.transaction.PlatformTransactionManager historyTm) {
        this.historyTx = new TransactionTemplate(historyTm);
    }

    @Transactional(readOnly = true)
    public GameInfo findGameByCode(String code) {
        try {
            Object[] r = (Object[]) em.createNativeQuery(
                            "SELECT TOP 1 id, code, name, min_bet, max_bet FROM game.games WHERE code=?")
                    .setParameter(1, code)
                    .getSingleResult();
            return new GameInfo(
                    ((Number) r[0]).longValue(),
                    (String) r[1],
                    (String) r[2],
                    ((Number) r[3]).longValue(),
                    ((Number) r[4]).longValue()
            );
        } catch (NoResultException e) {
            return null;
        }
    }

    @Transactional
    public long ensureDemoUser(String username) {
        // Demo helper (not used when authentication is enabled)
        try {
            Object v = em.createNativeQuery("SELECT TOP 1 id FROM core.users WHERE username=?")
                    .setParameter(1, username)
                    .getSingleResult();
            return ((Number) v).longValue();
        } catch (NoResultException ignored) {
        }

        Object idObj = em.createNativeQuery(
                        "INSERT INTO core.users(username, status) OUTPUT INSERTED.id VALUES (?, N'ACTIVE')")
                .setParameter(1, username)
                .getSingleResult();
        long uid = ((Number) idObj).longValue();

        // Create credentials row (demo password)
        em.createNativeQuery(
                        "IF NOT EXISTS (SELECT 1 FROM core.user_credentials WHERE user_id=?) " +
                                "INSERT INTO core.user_credentials(user_id, password_hash) VALUES(?, ?)")
                .setParameter(1, uid)
                .setParameter(2, uid)
                .setParameter(3, "demo")
                .executeUpdate();

        // Assign PLAYER role if exists
        em.createNativeQuery(
                        "INSERT INTO core.user_roles(user_id, role_id) " +
                                "SELECT ?, r.id FROM core.roles r WHERE r.code=N'PLAYER' " +
                                "AND NOT EXISTS (SELECT 1 FROM core.user_roles ur WHERE ur.user_id=? AND ur.role_id=r.id)")
                .setParameter(1, uid)
                .setParameter(2, uid)
                .executeUpdate();

        return uid;
    }

    @Transactional
    public long ensureChipWallet(long userId) {
        StoredProcedureQuery sp = em.createStoredProcedureQuery("wallet.sp_wallet_create_for_user");
        sp.registerStoredProcedureParameter("UserId", Long.class, ParameterMode.IN);
        sp.setParameter("UserId", userId);
        sp.execute();

        try {
            Object v = em.createNativeQuery(
                            "SELECT TOP 1 id FROM wallet.wallets WHERE user_id=? AND currency_code=N'CHIP'")
                    .setParameter(1, userId)
                    .getSingleResult();
            return ((Number) v).longValue();
        } catch (NoResultException e) {
            throw new IllegalStateException("Wallet not found for user=" + userId);
        }
    }

    @Transactional(readOnly = true)
    public long getChipBalance(long walletId) {
        Object v = em.createNativeQuery("SELECT available_balance FROM wallet.wallets WHERE id=?")
                .setParameter(1, walletId)
                .getSingleResult();
        return v == null ? 0 : ((Number) v).longValue();
    }

    @Transactional
    public void creditInitialChipsIfEmpty(long walletId, long amount) {
        long bal = getChipBalance(walletId);
        if (bal > 0) return;
        applyLedger(walletId, "BONUS", "CREDIT", amount, "DEMO", 0L, "DEMO_INIT_" + walletId);
    }

    @Transactional
    public void applyLedger(long walletId, String type, String direction, long amount, String refType, long refId, String idemKey) {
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
        sp.setParameter("IdempotencyKey", idemKey);
        sp.execute();
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public long createRound(long gameId) {
        // Serialize round_no allocation
        Object nextObj = historyEm.createNativeQuery(
                        "SELECT ISNULL(MAX(round_no),0)+1 FROM game.game_rounds WITH (UPDLOCK, HOLDLOCK) WHERE game_id=? AND room_id IS NULL")
                .setParameter(1, gameId)
                .getSingleResult();
        long nextNo = nextObj == null ? 1L : ((Number) nextObj).longValue();

        Object idObj = historyEm.createNativeQuery(
                        "INSERT INTO game.game_rounds(game_id, room_id, round_no, status) " +
                                "OUTPUT INSERTED.id VALUES (?, NULL, ?, N'OPEN')")
                .setParameter(1, gameId)
                .setParameter(2, nextNo)
                .getSingleResult();
        return ((Number) idObj).longValue();
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public long createBet(long roundId, long userId, long stake) {
        String clientReq = UUID.randomUUID().toString();
        Object idObj = historyEm.createNativeQuery(
                        "INSERT INTO game.bets(round_id, user_id, total_stake, status, client_request_id) " +
                                "OUTPUT INSERTED.id VALUES (?,?,?,N'PLACED',?)")
                .setParameter(1, roundId)
                .setParameter(2, userId)
                .setParameter(3, stake)
                .setParameter(4, clientReq)
                .getSingleResult();
        return ((Number) idObj).longValue();
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public void createBetItem(long betId, long stake, long payout, String result) {
        historyEm.createNativeQuery(
                        "INSERT INTO game.bet_items(bet_id, bet_type_code, selection_code, stake, odds, payout, result_status) " +
                                "VALUES (?,?,?, ?, 1.000000, ?, ?)")
                .setParameter(1, betId)
                .setParameter(2, "SPIN")
                .setParameter(3, "WAYS_2000")
                .setParameter(4, stake)
                .setParameter(5, payout)
                .setParameter(6, result)
                .executeUpdate();
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public void createBetItemDetailed(long betId, String betTypeCode, String selectionCode, long stake, double odds, long payout, String result) {
        historyEm.createNativeQuery(
                        "INSERT INTO game.bet_items(bet_id, bet_type_code, selection_code, stake, odds, payout, result_status) " +
                                "VALUES (?,?,?, ?, ?, ?, ?)")
                .setParameter(1, betId)
                .setParameter(2, betTypeCode)
                .setParameter(3, selectionCode)
                .setParameter(4, stake)
                .setParameter(5, odds)
                .setParameter(6, payout)
                .setParameter(7, result)
                .executeUpdate();
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public void settleBetAndRound(long betId, long roundId, String outcomeJson) {
        historyEm.createNativeQuery("UPDATE game.bets SET status=N'SETTLED', settled_at=SYSUTCDATETIME() WHERE id=?")
                .setParameter(1, betId)
                .executeUpdate();
        historyEm.createNativeQuery("UPDATE game.game_rounds SET status=N'SETTLED', settled_at=SYSUTCDATETIME(), outcome_json=? WHERE id=?")
                .setParameter(1, outcomeJson)
                .setParameter(2, roundId)
                .executeUpdate();
    }

    @Transactional
    public void ensureJackpotPool(long gameId) {
        em.createNativeQuery(
                        "IF NOT EXISTS (SELECT 1 FROM game.jackpot_pools WHERE game_id=?) " +
                                "INSERT INTO game.jackpot_pools(game_id, pool_balance, contribution_rate) VALUES (?, 0, 0.010000)")
                .setParameter(1, gameId)
                .setParameter(2, gameId)
                .executeUpdate();
    }

    @Transactional(readOnly = true)
    public Long findPrimaryRoleId(long userId) {
        try {
            Object v = em.createNativeQuery(
                            "SELECT TOP 1 role_id FROM core.user_roles WHERE user_id=? ORDER BY role_id ASC")
                    .setParameter(1, userId)
                    .getSingleResult();
            return v == null ? null : ((Number) v).longValue();
        } catch (NoResultException ex) {
            return null;
        }
    }

    @Transactional
    public long getJackpotPool(long gameId) {
        ensureJackpotPool(gameId);
        Object v = em.createNativeQuery("SELECT pool_balance FROM game.jackpot_pools WHERE game_id=?")
                .setParameter(1, gameId)
                .getSingleResult();
        return v == null ? 0L : ((Number) v).longValue();
    }

    @Transactional
    public double getJackpotRate(long gameId) {
        ensureJackpotPool(gameId);
        Object v = em.createNativeQuery("SELECT contribution_rate FROM game.jackpot_pools WHERE game_id=?")
                .setParameter(1, gameId)
                .getSingleResult();
        if (v == null) return 0.0;
        if (v instanceof BigDecimal bd) return bd.doubleValue();
        return ((Number) v).doubleValue();
    }

    @Transactional
    public void addJackpotContribution(long gameId, long amount) {
        ensureJackpotPool(gameId);
        em.createNativeQuery(
                        "UPDATE game.jackpot_pools SET pool_balance = pool_balance + ?, updated_at = SYSUTCDATETIME() WHERE game_id=?")
                .setParameter(1, amount)
                .setParameter(2, gameId)
                .executeUpdate();
    }

    @Transactional
    public void jackpotWinAndCarryOver(long gameId, long roundId, long userId, long winAmount, long carryOver) {
        ensureJackpotPool(gameId);
        // Insert into HISTORY DB (separate transaction manager)
        historyTx.executeWithoutResult(status -> historyEm.createNativeQuery(
                        "INSERT INTO game.jackpot_wins(round_id, user_id, amount) VALUES (?,?,?)")
                .setParameter(1, roundId)
                .setParameter(2, userId)
                .setParameter(3, winAmount)
                .executeUpdate());

        // Update the aggregated jackpot pool in CORE DB
        em.createNativeQuery(
                        "UPDATE game.jackpot_pools SET pool_balance=?, last_won_at=SYSUTCDATETIME(), updated_at=SYSUTCDATETIME() WHERE game_id=?")
                .setParameter(1, carryOver)
                .setParameter(2, gameId)
                .executeUpdate();
    }
}