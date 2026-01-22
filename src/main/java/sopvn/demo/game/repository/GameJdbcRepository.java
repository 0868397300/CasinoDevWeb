package sopvn.demo.game.repository;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.SimpleJdbcCall;
import org.springframework.stereotype.Repository;
import sopvn.demo.game.dto.GameInfo;

import java.sql.Types;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

@Repository
public class GameJdbcRepository {

    private final JdbcTemplate jdbc;

    public GameJdbcRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<GameInfo> GAME_MAPPER = (rs, i) -> new GameInfo(
            rs.getLong("id"),
            rs.getString("code"),
            rs.getString("name"),
            rs.getLong("min_bet"),
            rs.getLong("max_bet")
    );

    public GameInfo findGameByCode(String code) {
        try {
            return jdbc.queryForObject(
                    "SELECT TOP 1 id, code, name, min_bet, max_bet FROM game.games WHERE code=?",
                    GAME_MAPPER,
                    code
            );
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    public long ensureDemoUser(String username) {
        // Demo helper (not used when authentication is enabled)
        Long existing = jdbc.query(
                "SELECT TOP 1 id FROM core.users WHERE username=?",
                (rs) -> rs.next() ? rs.getLong(1) : null,
                username
        );
        if (existing != null) return existing;

        // Create user
        jdbc.update(
                "INSERT INTO core.users(username, status) VALUES (?, N'ACTIVE')",
                username
        );
        Long uid = jdbc.queryForObject("SELECT id FROM core.users WHERE username=?", Long.class, username);
        if (uid == null) throw new IllegalStateException("Failed to create demo user");

        // Create credentials row (demo password)
        jdbc.update(
                "IF NOT EXISTS (SELECT 1 FROM core.user_credentials WHERE user_id=?) " +
                        "INSERT INTO core.user_credentials(user_id, password_hash) VALUES(?, ?)" ,
                uid, uid, "demo"
        );

        // Assign PLAYER role if exists
        jdbc.update(
                "INSERT INTO core.user_roles(user_id, role_id) " +
                        "SELECT ?, r.id FROM core.roles r WHERE r.code=N'PLAYER' " +
                        "AND NOT EXISTS (SELECT 1 FROM core.user_roles ur WHERE ur.user_id=? AND ur.role_id=r.id)",
                uid, uid
        );

        return uid;
    }

    public long ensureChipWallet(long userId) {
        // call wallet.sp_wallet_create_for_user
        new SimpleJdbcCall(jdbc)
                .withSchemaName("wallet")
                .withProcedureName("sp_wallet_create_for_user")
                .declareParameters(
                        new org.springframework.jdbc.core.SqlParameter("@UserId", Types.BIGINT)
                )
                .execute(Map.of("@UserId", userId));

        Long walletId = jdbc.queryForObject(
                "SELECT TOP 1 id FROM wallet.wallets WHERE user_id=? AND currency_code=N'CHIP'",
                Long.class,
                userId
        );
        if (walletId == null) throw new IllegalStateException("Wallet not found for user=" + userId);
        return walletId;
    }

    public long getChipBalance(long walletId) {
        Long bal = jdbc.queryForObject(
                "SELECT available_balance FROM wallet.wallets WHERE id=?",
                Long.class,
                walletId
        );
        return bal == null ? 0 : bal;
    }

    public void creditInitialChipsIfEmpty(long walletId, long amount) {
        long bal = getChipBalance(walletId);
        if (bal > 0) return;
        applyLedger(walletId, "BONUS", "CREDIT", amount, "DEMO", 0L, "DEMO_INIT_" + walletId);
    }

    public void applyLedger(long walletId, String type, String direction, long amount, String refType, long refId, String idemKey) {
        new SimpleJdbcCall(jdbc)
                .withSchemaName("wallet")
                .withProcedureName("sp_wallet_apply_ledger")
                .declareParameters(
                        new org.springframework.jdbc.core.SqlParameter("@WalletId", Types.BIGINT),
                        new org.springframework.jdbc.core.SqlParameter("@Type", Types.NVARCHAR),
                        new org.springframework.jdbc.core.SqlParameter("@Direction", Types.NVARCHAR),
                        new org.springframework.jdbc.core.SqlParameter("@Amount", Types.BIGINT),
                        new org.springframework.jdbc.core.SqlParameter("@RefType", Types.NVARCHAR),
                        new org.springframework.jdbc.core.SqlParameter("@RefId", Types.BIGINT),
                        new org.springframework.jdbc.core.SqlParameter("@IdempotencyKey", Types.NVARCHAR)
                )
                .execute(Map.of(
                        "@WalletId", walletId,
                        "@Type", type,
                        "@Direction", direction,
                        "@Amount", amount,
                        "@RefType", refType,
                        "@RefId", refId,
                        "@IdempotencyKey", idemKey
                ));
    }

    public long createRound(long gameId) {
        Long nextNo = jdbc.queryForObject(
                "SELECT ISNULL(MAX(round_no),0)+1 FROM game.game_rounds WHERE game_id=? AND room_id IS NULL",
                Long.class,
                gameId
        );
        if (nextNo == null) nextNo = 1L;
        jdbc.update(
                "INSERT INTO game.game_rounds(game_id, room_id, round_no, status) VALUES (?, NULL, ?, N'OPEN')",
                gameId, nextNo
        );
        Long roundId = jdbc.queryForObject(
                "SELECT TOP 1 id FROM game.game_rounds WHERE game_id=? AND room_id IS NULL AND round_no=?",
                Long.class,
                gameId, nextNo
        );
        if (roundId == null) throw new IllegalStateException("Failed to create round");
        return roundId;
    }

    public long createBet(long roundId, long userId, long stake) {
        String clientReq = UUID.randomUUID().toString();
        jdbc.update(
                "INSERT INTO game.bets(round_id, user_id, total_stake, status, client_request_id) VALUES (?,?,?,N'PLACED',?)",
                roundId, userId, stake, clientReq
        );
        Long betId = jdbc.queryForObject(
                "SELECT TOP 1 id FROM game.bets WHERE round_id=? AND user_id=? AND client_request_id=?",
                Long.class,
                roundId, userId, clientReq
        );
        if (betId == null) throw new IllegalStateException("Failed to create bet");
        return betId;
    }

    public void createBetItem(long betId, long stake, long payout, String result) {
        jdbc.update(
                "INSERT INTO game.bet_items(bet_id, bet_type_code, selection_code, stake, odds, payout, result_status) " +
                        "VALUES (?,?,?, ?, 1.000000, ?, ?)",
                betId, "SPIN", "WAYS_2000", stake, payout, result
        );
    }

    public void settleBetAndRound(long betId, long roundId, String outcomeJson) {
        jdbc.update("UPDATE game.bets SET status=N'SETTLED', settled_at=SYSUTCDATETIME() WHERE id=?", betId);
        jdbc.update("UPDATE game.game_rounds SET status=N'SETTLED', settled_at=SYSUTCDATETIME(), outcome_json=? WHERE id=?", outcomeJson, roundId);
    }

    public long getJackpotPool(long gameId) {
        Long v = jdbc.queryForObject("SELECT pool_balance FROM game.jackpot_pools WHERE game_id=?", Long.class, gameId);
        return v == null ? 0L : v;
    }

    public double getJackpotRate(long gameId) {
        Double v = jdbc.queryForObject("SELECT contribution_rate FROM game.jackpot_pools WHERE game_id=?", Double.class, gameId);
        return v == null ? 0.0 : v;
    }

    public void addJackpotContribution(long gameId, long amount) {
        jdbc.update(
                "UPDATE game.jackpot_pools SET pool_balance = pool_balance + ?, updated_at = SYSUTCDATETIME() WHERE game_id=?",
                amount, gameId
        );
    }

    public void jackpotWinAndCarryOver(long gameId, long roundId, long userId, long winAmount, long carryOver) {
        // Log
        jdbc.update("INSERT INTO game.jackpot_wins(round_id, user_id, amount) VALUES (?,?,?)", roundId, userId, winAmount);
        // Reset pool to carryOver
        jdbc.update(
                "UPDATE game.jackpot_pools SET pool_balance=?, last_won_at=SYSUTCDATETIME(), updated_at=SYSUTCDATETIME() WHERE game_id=?",
                carryOver, gameId
        );
    }
}
