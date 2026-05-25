package sopvn.demo.gamedt.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Repository
public class JewelHistoryRepository {

    @PersistenceContext(unitName = "history")
    private EntityManager historyEm;

    @Transactional(transactionManager = "historyTransactionManager")
    public long createGameSession(long userId, long gameId) {
        Object idObj = historyEm.createNativeQuery("""
            INSERT INTO game.game_sessions(user_id, game_id, mode, status)
            OUTPUT INSERTED.id
            VALUES (?, ?, N'CHIP', N'STARTED')
        """)
                .setParameter(1, userId)
                .setParameter(2, gameId)
                .getSingleResult();

        return ((Number) idObj).longValue();
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public void endGameSession(long sessionId) {
        if (sessionId <= 0) return;

        historyEm.createNativeQuery("""
            UPDATE game.game_sessions
            SET status = N'ENDED', ended_at = SYSUTCDATETIME()
            WHERE id = ?
        """)
                .setParameter(1, sessionId)
                .executeUpdate();
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public long nextRoundNo(long gameId) {
        Object nextObj = historyEm.createNativeQuery("""
            SELECT ISNULL(MAX(round_no), 0) + 1
            FROM game.game_rounds WITH (UPDLOCK, HOLDLOCK)
            WHERE game_id = ? AND room_id IS NULL
        """)
                .setParameter(1, gameId)
                .getSingleResult();

        return nextObj == null ? 1L : ((Number) nextObj).longValue();
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public long createRound(long gameId, long roundNo) {
        Object idObj = historyEm.createNativeQuery("""
            INSERT INTO game.game_rounds(game_id, room_id, round_no, status, opened_at)
            OUTPUT INSERTED.id
            VALUES (?, NULL, ?, N'OPEN', SYSUTCDATETIME())
        """)
                .setParameter(1, gameId)
                .setParameter(2, roundNo)
                .getSingleResult();

        return ((Number) idObj).longValue();
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public long createBet(long roundId, long userId, long totalStake, String clientRequestId) {
        Object idObj = historyEm.createNativeQuery("""
            INSERT INTO game.bets(round_id, user_id, total_stake, status, placed_at, client_request_id)
            OUTPUT INSERTED.id
            VALUES (?, ?, ?, N'PLACED', SYSUTCDATETIME(), ?)
        """)
                .setParameter(1, roundId)
                .setParameter(2, userId)
                .setParameter(3, totalStake)
                .setParameter(4, clientRequestId)
                .getSingleResult();

        return ((Number) idObj).longValue();
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public void createBetItem(long betId,
                              String selectionCode,
                              long stake,
                              BigDecimal odds,
                              long payout,
                              String resultStatus) {
        historyEm.createNativeQuery("""
            INSERT INTO game.bet_items(bet_id, bet_type_code, selection_code, stake, odds, payout, result_status)
            VALUES (?, N'JEWEL', ?, ?, ?, ?, ?)
        """)
                .setParameter(1, betId)
                .setParameter(2, selectionCode)
                .setParameter(3, stake)
                .setParameter(4, odds)
                .setParameter(5, payout)
                .setParameter(6, resultStatus)
                .executeUpdate();
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public void settleBetAndRound(long betId, long roundId, String outcomeJson) {
        historyEm.createNativeQuery("""
            UPDATE game.bets
            SET status = N'SETTLED', settled_at = SYSUTCDATETIME()
            WHERE id = ?
        """)
                .setParameter(1, betId)
                .executeUpdate();

        historyEm.createNativeQuery("""
            UPDATE game.game_rounds
            SET status = N'SETTLED', settled_at = SYSUTCDATETIME(), outcome_json = ?
            WHERE id = ?
        """)
                .setParameter(1, outcomeJson)
                .setParameter(2, roundId)
                .executeUpdate();
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public void cancelBetAndRound(long betId, long roundId, String outcomeJson) {
        if (betId > 0) {
            historyEm.createNativeQuery("""
                UPDATE game.bets
                SET status = N'CANCELED', settled_at = SYSUTCDATETIME()
                WHERE id = ?
            """)
                    .setParameter(1, betId)
                    .executeUpdate();
        }

        if (roundId > 0) {
            historyEm.createNativeQuery("""
                UPDATE game.game_rounds
                SET status = N'CANCELED', settled_at = SYSUTCDATETIME(), outcome_json = ?
                WHERE id = ?
            """)
                    .setParameter(1, outcomeJson)
                    .setParameter(2, roundId)
                    .executeUpdate();
        }
    }

    @Transactional(transactionManager = "historyTransactionManager")
    public void createGameResult(long roundId, String resultHash, String rngSeed) {
        try {
            Object existing = historyEm.createNativeQuery("""
                SELECT TOP 1 id
                FROM game.game_results
                WHERE round_id = ?
            """)
                    .setParameter(1, roundId)
                    .getSingleResult();

            historyEm.createNativeQuery("""
                UPDATE game.game_results
                SET result_hash = ?, rng_seed = ?
                WHERE id = ?
            """)
                    .setParameter(1, resultHash)
                    .setParameter(2, rngSeed)
                    .setParameter(3, ((Number) existing).longValue())
                    .executeUpdate();
        } catch (NoResultException ex) {
            historyEm.createNativeQuery("""
                INSERT INTO game.game_results(round_id, result_hash, rng_seed)
                VALUES (?, ?, ?)
            """)
                    .setParameter(1, roundId)
                    .setParameter(2, resultHash)
                    .setParameter(3, rngSeed)
                    .executeUpdate();
        }
    }

    @Transactional(transactionManager = "historyTransactionManager", readOnly = true)
    public List<Object[]> findRecentRounds(long userId, long gameId, int limit) {
        return historyEm.createNativeQuery("""
            SELECT
                r.id AS round_ref,
                TRY_CAST(JSON_VALUE(r.outcome_json, '$.clicks') AS int) AS clicks,
                TRY_CAST(JSON_VALUE(r.outcome_json, '$.multiplier') AS decimal(18,2)) AS multiplier,
                TRY_CAST(JSON_VALUE(r.outcome_json, '$.breakChance') AS decimal(18,4)) AS break_chance,
                b.total_stake AS stake,
                ISNULL((SELECT SUM(ISNULL(bi.payout,0)) FROM game.bet_items bi WHERE bi.bet_id = b.id), 0) AS payout,
                ISNULL((SELECT SUM(ISNULL(bi.payout,0)) FROM game.bet_items bi WHERE bi.bet_id = b.id), 0) - b.total_stake AS net,
                JSON_VALUE(r.outcome_json, '$.status') AS status,
                CONVERT(varchar(19), COALESCE(r.settled_at, b.settled_at, r.opened_at), 120) AS finished_at
            FROM game.bets b
            JOIN game.game_rounds r ON r.id = b.round_id
            WHERE b.user_id = ? AND r.game_id = ?
            ORDER BY COALESCE(r.settled_at, b.settled_at, r.opened_at) DESC, r.id DESC
        """)
                .setParameter(1, userId)
                .setParameter(2, gameId)
                .setMaxResults(limit)
                .getResultList();
    }
}