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
import sopvn.demo.game.dto.GameRuleOddsConfig;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.LinkedHashSet;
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
        return createRound(gameId, null);
    }

    /**
     * Tạo ván không có phòng và đóng băng cấu hình ngay tại thời điểm mở ván.
     * Dùng cho Crash/Plinko/Slots và các game một người chơi.
     */
    @Transactional(transactionManager = "historyTransactionManager")
    public long createRound(long gameId, GameRuleOddsConfig config) {
        // Serialize round_no allocation
        Object nextObj = historyEm.createNativeQuery(
                        "SELECT ISNULL(MAX(round_no),0)+1 FROM game.game_rounds WITH (UPDLOCK, HOLDLOCK) WHERE game_id=? AND room_id IS NULL")
                .setParameter(1, gameId)
                .getSingleResult();
        long nextNo = nextObj == null ? 1L : ((Number) nextObj).longValue();

        Object idObj = historyEm.createNativeQuery(
                        "INSERT INTO game.game_rounds(" +
                                "game_id,room_id,round_no,status,binding_id,ruleset_id,odds_profile_id," +
                                "rule_snapshot_json,odds_snapshot_json,config_applied_at) " +
                                "OUTPUT INSERTED.id VALUES (?,NULL,?,N'OPEN',?,?,?,?,?,SYSUTCDATETIME())")
                .setParameter(1, gameId)
                .setParameter(2, nextNo)
                .setParameter(3, config == null ? null : config.bindingId())
                .setParameter(4, config == null ? null : config.ruleSetId())
                .setParameter(5, config == null ? null : config.oddsProfileId())
                .setParameter(6, config == null ? null : config.ruleConfigJson())
                .setParameter(7, config == null ? null : config.oddsParamsJson())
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

    public record BaccaratRoomRow(
            Long roomId,
            String roomCode,
            String name,
            Long minBet,
            Long maxBet,
            Integer maxPlayers,
            String status,
            String mode
    ) {}
    public record RoundOutcomeRow(Long roundNo, String outcomeJson, LocalDateTime settledAt) {}
    public record PendingBetItemRow(Long betId, Long itemId, Long userId, String selectionCode, String betTypeCode, Long stake) {}
    public record UserRoundSummary(Long betCount, Long totalStake, Long totalPayout, String status) {}

    @Transactional(readOnly = true)
    public List<BaccaratRoomRow> listBaccaratRooms(String gameCode) {
        List<Object[]> rows = em.createNativeQuery(
                "SELECT r.id, r.room_code, r.name, r.min_bet, r.max_bet, r.max_players, r.status, r.mode " +
                        "FROM game.game_rooms r " +
                        "JOIN game.games g ON g.id = r.game_id " +
                        "WHERE g.code = ? AND UPPER(LTRIM(RTRIM(r.status))) = N'ACTIVE' " +
                        "ORDER BY r.room_code ASC")
                .setParameter(1, gameCode)
                .getResultList();

        List<BaccaratRoomRow> out = new ArrayList<>();

        for (Object[] r : rows) {
            out.add(new BaccaratRoomRow(
                    ((Number) r[0]).longValue(),
                    (String) r[1],
                    (String) r[2],
                    ((Number) r[3]).longValue(),
                    ((Number) r[4]).longValue(),
                    r[5] == null ? 0 : ((Number) r[5]).intValue(),
                    r[6] == null ? "ACTIVE" : r[6].toString(),
                    r[7] == null ? "CHIP" : r[7].toString()
            ));
        }

        return out;
    }
    
    @Transactional(readOnly = true)
    public boolean isActiveRoom(String gameCode, String roomCode) {
        if (gameCode == null || gameCode.isBlank() || roomCode == null || roomCode.isBlank()) {
            return false;
        }

        Object count = em.createNativeQuery(
                        "SELECT COUNT(1) " +
                                "FROM game.game_rooms r " +
                                "JOIN game.games g ON g.id = r.game_id " +
                                "WHERE g.code = ? AND r.room_code = ? AND UPPER(LTRIM(RTRIM(r.status))) = N'ACTIVE'")
                .setParameter(1, gameCode)
                .setParameter(2, roomCode)
                .getSingleResult();

        return count != null && ((Number) count).longValue() > 0L;
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public long startGameSession(long userId, long gameId, String mode) {
        String normalizedMode = (mode == null || mode.isBlank()) ? "CHIP" : mode.trim().toUpperCase();
        historyEm.createNativeQuery(
                        "UPDATE game.game_sessions SET status=N'ENDED', ended_at=COALESCE(ended_at, SYSUTCDATETIME()) " +
                                "WHERE user_id=? AND game_id=? AND status<>N'ENDED'")
                .setParameter(1, userId)
                .setParameter(2, gameId)
                .executeUpdate();

        Object idObj = historyEm.createNativeQuery(
                        "INSERT INTO game.game_sessions(user_id, game_id, mode, status, started_at) OUTPUT INSERTED.id " +
                                "VALUES (?,?,?,N'STARTED',SYSUTCDATETIME())")
                .setParameter(1, userId)
                .setParameter(2, gameId)
                .setParameter(3, normalizedMode)
                .getSingleResult();
        return ((Number) idObj).longValue();
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public long createBaccaratRound(long gameId,
                                    long roomId,
                                    LocalDateTime openedAt,
                                    LocalDateTime closeBetsAt,
                                    String status,
                                    GameRuleOddsConfig config) {
        Object nextObj = historyEm.createNativeQuery(
                        "SELECT ISNULL(MAX(round_no),0)+1 FROM game.game_rounds WITH (UPDLOCK, HOLDLOCK) WHERE game_id=? AND room_id=?")
                .setParameter(1, gameId)
                .setParameter(2, roomId)
                .getSingleResult();
        long nextNo = nextObj == null ? 1L : ((Number) nextObj).longValue();

        Object idObj = historyEm.createNativeQuery(
                        "INSERT INTO game.game_rounds(" +
                                "game_id, room_id, round_no, status, opened_at, close_bets_at, " +
                                "binding_id, ruleset_id, odds_profile_id, rule_snapshot_json, odds_snapshot_json, config_applied_at" +
                                ") OUTPUT INSERTED.id VALUES (?,?,?,?,?,?,?,?,?,?,?,SYSUTCDATETIME())")
                .setParameter(1, gameId)
                .setParameter(2, roomId)
                .setParameter(3, nextNo)
                .setParameter(4, status)
                .setParameter(5, openedAt)
                .setParameter(6, closeBetsAt)
                .setParameter(7, config == null ? null : config.bindingId())
                .setParameter(8, config == null ? null : config.ruleSetId())
                .setParameter(9, config == null ? null : config.oddsProfileId())
                .setParameter(10, config == null ? null : config.ruleConfigJson())
                .setParameter(11, config == null ? null : config.oddsParamsJson())
                .getSingleResult();
        return ((Number) idObj).longValue();
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public long createBaccaratRound(long gameId,
                                    long roomId,
                                    LocalDateTime openedAt,
                                    LocalDateTime closeBetsAt,
                                    String status) {
        return createBaccaratRound(gameId, roomId, openedAt, closeBetsAt, status, null);
    }

    @Transactional(transactionManager = "historyTransactionManager", readOnly = true)
    public long findRoundNo(long roundId) {
        Object v = historyEm.createNativeQuery("SELECT round_no FROM game.game_rounds WHERE id=?")
                .setParameter(1, roundId)
                .getSingleResult();
        return v == null ? 0L : ((Number) v).longValue();
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public void updateRoundStatus(long roundId, String status) {
        historyEm.createNativeQuery("UPDATE game.game_rounds SET status=? WHERE id=?")
                .setParameter(1, status)
                .setParameter(2, roundId)
                .executeUpdate();
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public void updateRoundStatusAndOutcome(long roundId, String status, LocalDateTime settledAt, String outcomeJson) {
        historyEm.createNativeQuery("UPDATE game.game_rounds SET status=?, settled_at=?, outcome_json=? WHERE id=?")
                .setParameter(1, status)
                .setParameter(2, settledAt)
                .setParameter(3, outcomeJson)
                .setParameter(4, roundId)
                .executeUpdate();
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public void insertRoomEvent(long roomId, Long roundId, String eventType, String payloadJson) {
        historyEm.createNativeQuery(
                        "INSERT INTO game.room_state_events(room_id, round_id, event_type, payload_json) VALUES (?,?,?,?)")
                .setParameter(1, roomId)
                .setParameter(2, roundId)
                .setParameter(3, eventType)
                .setParameter(4, payloadJson)
                .executeUpdate();
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public void insertGameResult(long roundId, String resultHash, String rngSeed) {
        historyEm.createNativeQuery(
                        "IF NOT EXISTS (SELECT 1 FROM game.game_results WHERE round_id=?) " +
                                "INSERT INTO game.game_results(round_id, result_hash, rng_seed) VALUES (?,?,?)")
                .setParameter(1, roundId)
                .setParameter(2, roundId)
                .setParameter(3, resultHash)
                .setParameter(4, rngSeed)
                .executeUpdate();
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public long createBaccaratBet(long roundId, long userId, long stake, String clientRequestId) {
        Object idObj = historyEm.createNativeQuery(
                        "INSERT INTO game.bets(round_id, user_id, total_stake, status, placed_at, client_request_id) OUTPUT INSERTED.id " +
                                "VALUES (?,?,?,N'PLACED',SYSUTCDATETIME(),?)")
                .setParameter(1, roundId)
                .setParameter(2, userId)
                .setParameter(3, stake)
                .setParameter(4, clientRequestId)
                .getSingleResult();
        return ((Number) idObj).longValue();
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public void createBaccaratBetItem(long betId, String betTypeCode, String selectionCode, long stake, BigDecimal odds) {
        historyEm.createNativeQuery(
                        "INSERT INTO game.bet_items(bet_id, bet_type_code, selection_code, stake, odds, payout, result_status) " +
                                "VALUES (?,?,?,?,?,0,N'VOID')")
                .setParameter(1, betId)
                .setParameter(2, betTypeCode)
                .setParameter(3, selectionCode)
                .setParameter(4, stake)
                .setParameter(5, odds)
                .executeUpdate();
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public void markBetCancelled(long betId) {
        historyEm.createNativeQuery("UPDATE game.bets SET status=N'CANCELED', settled_at=SYSUTCDATETIME() WHERE id=?")
                .setParameter(1, betId)
                .executeUpdate();
    }

    @Transactional(transactionManager = "historyTransactionManager", readOnly = true)
    public Map<String, Long> sumRoundSelectionTotals(long roundId) {
        List<Object[]> rows = historyEm.createNativeQuery(
                        "SELECT bi.selection_code, SUM(bi.stake) " +
                                "FROM game.bet_items bi JOIN game.bets b ON b.id = bi.bet_id " +
                                "WHERE b.round_id=? AND b.status IN (N'PLACED', N'SETTLED') " +
                                "GROUP BY bi.selection_code")
                .setParameter(1, roundId)
                .getResultList();
        Map<String, Long> out = new LinkedHashMap<>();
        for (Object[] r : rows) {
            out.put((String) r[0], ((Number) r[1]).longValue());
        }
        return out;
    }

    @Transactional(transactionManager = "historyTransactionManager", readOnly = true)
    public int countPlayersInRound(long roundId) {
        Object v = historyEm.createNativeQuery(
                        "SELECT COUNT(DISTINCT user_id) FROM game.bets WHERE round_id=? AND status IN (N'PLACED', N'SETTLED')")
                .setParameter(1, roundId)
                .getSingleResult();
        return v == null ? 0 : ((Number) v).intValue();
    }

    @Transactional(transactionManager = "historyTransactionManager", readOnly = true, timeout = 4)
    public List<RoundOutcomeRow> findRecentSettledOutcomes(long roomId, int limit) {
        int top = Math.max(1, Math.min(limit, 200));
        List<Object[]> rows = historyEm.createNativeQuery(
                        "SELECT TOP (" + top + ") round_no, outcome_json, settled_at " +
                                "FROM game.game_rounds WITH (READPAST) " +
                                "WHERE room_id=? AND status=N'SETTLED' " +
                                "ORDER BY round_no DESC")
                .setParameter(1, roomId)
                .setHint("jakarta.persistence.query.timeout", 3000)
                .getResultList();
        List<RoundOutcomeRow> out = new ArrayList<>();
        for (Object[] r : rows) {
            out.add(new RoundOutcomeRow(
                    ((Number) r[0]).longValue(),
                    (String) r[1],
                    toLocalDateTime(r[2])
            ));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public Long findGameIdByCode(String gameCode) {
        try {
            Object id = em.createNativeQuery("SELECT id FROM game.games WHERE code = ?")
                    .setParameter(1, gameCode)
                    .getSingleResult();
            return id == null ? null : ((Number) id).longValue();
        } catch (NoResultException ex) {
            return null;
        }
    }

    @Transactional(transactionManager = "historyTransactionManager", readOnly = true, timeout = 4)
    public List<RoundOutcomeRow> findRecentSettledOutcomesByGameId(long gameId, int limit) {
        int top = Math.max(1, Math.min(limit, 200));
        List<Object[]> rows = historyEm.createNativeQuery(
                        "SELECT TOP (" + top + ") round_no, outcome_json, settled_at " +
                                "FROM game.game_rounds WITH (READPAST) " +
                                "WHERE game_id=? AND status=N'SETTLED' " +
                                "ORDER BY settled_at DESC, id DESC")
                .setParameter(1, gameId)
                .setHint("jakarta.persistence.query.timeout", 3000)
                .getResultList();
        List<RoundOutcomeRow> out = new ArrayList<>();
        for (Object[] r : rows) {
            out.add(new RoundOutcomeRow(
                    ((Number) r[0]).longValue(),
                    (String) r[1],
                    toLocalDateTime(r[2])
            ));
        }
        return out;
    }

    @Transactional(transactionManager = "historyTransactionManager", readOnly = true)
    public LocalDateTime findLastShuffleAt(long roomId) {
        List<?> rows = historyEm.createNativeQuery(
                        "SELECT TOP (1) created_at FROM game.room_state_events WHERE room_id=? AND event_type IN (N'SHOE_SHUFFLED', N'SHUFFLE_SHOE') ORDER BY id DESC")
                .setParameter(1, roomId)
                .getResultList();
        if (rows == null || rows.isEmpty()) {
            return null;
        }
        return toLocalDateTime(rows.get(0));
    }

    @Transactional(transactionManager = "historyTransactionManager", readOnly = true)
    public List<Map<String, Object>> findRecentRoomEvents(long roomId, int limit) {
        int top = Math.max(1, limit);
        List<Object[]> rows = historyEm.createNativeQuery(
                        "SELECT TOP (" + top + ") event_type, payload_json, created_at FROM game.room_state_events WHERE room_id=? ORDER BY id DESC")
                .setParameter(1, roomId)
                .getResultList();
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object[] r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("eventType", r[0]);
            m.put("payloadJson", r[1]);
            LocalDateTime createdAt = toLocalDateTime(r[2]);
            m.put("createdAt", createdAt == null ? null : createdAt.toString());
            out.add(m);
        }
        return out;
    }

    private LocalDateTime toLocalDateTime(Object value) {
        if (value == null) return null;
        if (value instanceof LocalDateTime ldt) return ldt;
        if (value instanceof java.sql.Timestamp ts) return ts.toLocalDateTime();
        if (value instanceof java.time.OffsetDateTime odt) return odt.toLocalDateTime();
        if (value instanceof java.util.Date d) return new java.sql.Timestamp(d.getTime()).toLocalDateTime();
        throw new IllegalStateException("Unsupported datetime type: " + value.getClass().getName());
    }

    @Transactional(transactionManager = "historyTransactionManager", readOnly = true)
    public List<PendingBetItemRow> findPendingBetItems(long roundId) {
        List<Object[]> rows = historyEm.createNativeQuery(
                        "SELECT b.id AS bet_id, bi.id AS item_id, b.user_id, bi.selection_code, bi.bet_type_code, bi.stake " +
                                "FROM game.bets b " +
                                "JOIN game.bet_items bi ON bi.bet_id = b.id " +
                                "WHERE b.round_id=? AND b.status=N'PLACED'")
                .setParameter(1, roundId)
                .getResultList();
        List<PendingBetItemRow> out = new ArrayList<>();
        for (Object[] r : rows) {
            out.add(new PendingBetItemRow(
                    ((Number) r[0]).longValue(),
                    ((Number) r[1]).longValue(),
                    ((Number) r[2]).longValue(),
                    (String) r[3],
                    (String) r[4],
                    ((Number) r[5]).longValue()
            ));
        }
        return out;
    }


    @Transactional(transactionManager = "historyTransactionManager", readOnly = true)
    public Set<String> findUserSelectionCodes(long roundId, long userId) {
        List<?> rows = historyEm.createNativeQuery(
                        "SELECT DISTINCT UPPER(LTRIM(RTRIM(bi.selection_code))) " +
                                "FROM game.bet_items bi " +
                                "JOIN game.bets b ON b.id = bi.bet_id " +
                                "WHERE b.round_id=? AND b.user_id=? " +
                                "AND b.status IN (N'PLACED', N'SETTLED') " +
                                "AND bi.selection_code IS NOT NULL")
                .setParameter(1, roundId)
                .setParameter(2, userId)
                .getResultList();

        Set<String> result = new LinkedHashSet<>();
        for (Object row : rows) {
            if (row == null) continue;
            String code = String.valueOf(row).trim().toUpperCase(java.util.Locale.ROOT);
            if (!code.isEmpty()) result.add(code);
        }
        return result;
    }

    @Transactional(transactionManager = "historyTransactionManager", readOnly = true)
    public UserRoundSummary findUserRoundSummary(long roundId, long userId) {
        List<Object[]> rows = historyEm.createNativeQuery(
                        "SELECT COUNT(*), COALESCE(SUM(b.total_stake), 0), COALESCE(SUM(ISNULL(p.payout, 0)), 0), MAX(b.status) " +
                                "FROM game.bets b " +
                                "OUTER APPLY (SELECT SUM(ISNULL(bi.payout, 0)) AS payout FROM game.bet_items bi WHERE bi.bet_id = b.id) p " +
                                "WHERE b.round_id=? AND b.user_id=?")
                .setParameter(1, roundId)
                .setParameter(2, userId)
                .getResultList();
        if (rows.isEmpty()) return null;
        Object[] r = rows.getFirst();
        long betCount = r[0] == null ? 0L : ((Number) r[0]).longValue();
        if (betCount <= 0) return null;
        long totalStake = r[1] == null ? 0L : ((Number) r[1]).longValue();
        long totalPayout = r[2] == null ? 0L : ((Number) r[2]).longValue();
        String status = r[3] == null ? null : r[3].toString();
        return new UserRoundSummary(betCount, totalStake, totalPayout, status);
    }

    public record BetItemSettlement(long itemId, long payout, String resultStatus) {}

    @Transactional(transactionManager = "historyTransactionManager")
    public void applyBetItemSettlementsAtomically(List<BetItemSettlement> settlements) {
        if (settlements == null || settlements.isEmpty()) return;
        for (BetItemSettlement settlement : settlements) {
            historyEm.createNativeQuery("UPDATE game.bet_items SET payout=?, result_status=? WHERE id=?")
                    .setParameter(1, settlement.payout())
                    .setParameter(2, settlement.resultStatus())
                    .setParameter(3, settlement.itemId())
                    .executeUpdate();
        }
        historyEm.flush();
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public void markBetsSettledAtomically(Collection<Long> betIds) {
        if (betIds == null || betIds.isEmpty()) return;
        for (Long betId : betIds) {
            if (betId == null) continue;
            historyEm.createNativeQuery("UPDATE game.bets SET status=N'SETTLED', settled_at=SYSUTCDATETIME() WHERE id=? AND status=N'PLACED'")
                    .setParameter(1, betId)
                    .executeUpdate();
        }
        historyEm.flush();
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public void applyBetItemSettlement(long itemId, long payout, String resultStatus) {
        historyEm.createNativeQuery("UPDATE game.bet_items SET payout=?, result_status=? WHERE id=?")
                .setParameter(1, payout)
                .setParameter(2, resultStatus)
                .setParameter(3, itemId)
                .executeUpdate();
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public void markBetSettled(long betId) {
        historyEm.createNativeQuery("UPDATE game.bets SET status=N'SETTLED', settled_at=SYSUTCDATETIME() WHERE id=?")
                .setParameter(1, betId)
                .executeUpdate();
    }

}