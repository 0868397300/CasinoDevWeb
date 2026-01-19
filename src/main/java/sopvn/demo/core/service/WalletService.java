package sopvn.demo.core.service;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class WalletService {

    private final JdbcTemplate jdbc;

    public WalletService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public long ensureWallet(long userId) {
        try {
            Long id = jdbc.queryForObject(
                "SELECT id FROM wallet.wallets WHERE user_id=? AND currency_code=N'CHIP'",
                Long.class,
                userId
            );
            if (id != null) return id;
        } catch (EmptyResultDataAccessException ignored) {
        }

        // create via stored procedure
        jdbc.update("EXEC wallet.sp_wallet_create_for_user ?", userId);

        Long id2 = jdbc.queryForObject(
            "SELECT id FROM wallet.wallets WHERE user_id=? AND currency_code=N'CHIP'",
            Long.class,
            userId
        );
        if (id2 == null) throw new IllegalStateException("Failed to create wallet for user " + userId);
        return id2;
    }

    public long getAvailableBalance(long walletId) {
        Long v = jdbc.queryForObject(
            "SELECT available_balance FROM wallet.wallets WHERE id=?",
            Long.class,
            walletId
        );
        return v == null ? 0L : v;
    }

    public void debit(long walletId, String type, long amount, String refType, long refId, String idempotencyKey) {
        jdbc.update(
            "EXEC wallet.sp_wallet_apply_ledger ?,?,?,?,?,?,?",
            walletId, type, "DEBIT", amount, refType, refId, idempotencyKey
        );
    }

    public void credit(long walletId, String type, long amount, String refType, long refId, String idempotencyKey) {
        jdbc.update(
            "EXEC wallet.sp_wallet_apply_ledger ?,?,?,?,?,?,?",
            walletId, type, "CREDIT", amount, refType, refId, idempotencyKey
        );
    }
}
