package sopvn.demo.auth.repository;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class AccountRepository {

    private final JdbcTemplate jdbc;

    public AccountRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public boolean existsUsername(String username) {
        Integer c = jdbc.queryForObject(
                "SELECT COUNT(1) FROM core.users WHERE username = ?",
                Integer.class,
                username
        );
        return c != null && c > 0;
    }

    public boolean existsEmail(String email) {
        if (email == null || email.isBlank()) return false;
        Integer c = jdbc.queryForObject(
                "SELECT COUNT(1) FROM core.users WHERE email = ?",
                Integer.class,
                email
        );
        return c != null && c > 0;
    }

    public boolean existsPhone(String phone) {
        if (phone == null || phone.isBlank()) return false;
        Integer c = jdbc.queryForObject(
                "SELECT COUNT(1) FROM core.users WHERE phone = ?",
                Integer.class,
                phone
        );
        return c != null && c > 0;
    }

    public long insertUser(String username, String email, String phone) {
        String sql = """
                INSERT INTO core.users(username, email, phone, status)
                OUTPUT INSERTED.id
                VALUES (?, NULLIF(?, ''), NULLIF(?, ''), N'ACTIVE');
                """;
        Long id = jdbc.queryForObject(
                sql,
                Long.class,
                username,
                email == null ? "" : email.trim(),
                phone == null ? "" : phone.trim()
        );
        if (id == null) throw new IllegalStateException("Không thể tạo user (id null)");
        return id;
    }

    public void insertCredentials(long userId, String passwordHash) {
        jdbc.update(
                "INSERT INTO core.user_credentials(user_id, password_hash) VALUES(?, ?)",
                userId,
                passwordHash
        );
    }

    public long ensureRolePlayerAndGetId() {
        jdbc.update(
                "IF NOT EXISTS (SELECT 1 FROM core.roles WHERE code = N'PLAYER') " +
                        "INSERT INTO core.roles(code, name) VALUES (N'PLAYER', N'Player')"
        );
        Long roleId = jdbc.queryForObject(
                "SELECT TOP 1 id FROM core.roles WHERE code = N'PLAYER'",
                Long.class
        );
        if (roleId == null) throw new IllegalStateException("Không tìm thấy role PLAYER");
        return roleId;
    }

    public void assignRole(long userId, long roleId) {
        jdbc.update(
                "IF NOT EXISTS (SELECT 1 FROM core.user_roles WHERE user_id = ? AND role_id = ?) " +
                        "INSERT INTO core.user_roles(user_id, role_id) VALUES(?, ?)",
                userId, roleId, userId, roleId
        );
    }

    public void createDefaultWallet(long userId) {
        // Prefer stored procedure (idempotent + locking)
        jdbc.update("EXEC wallet.sp_wallet_create_for_user ?", userId);
    }

    public void writeSecurityEvent(Long userId, String type, String ip, String userAgent) {
        jdbc.update(
                "INSERT INTO core.security_events(user_id, type, ip, user_agent) VALUES(?, ?, ?, ?)",
                userId,
                type,
                ip,
                userAgent
        );
    }

    public Long findUserIdByLoginKey(String loginKey) {
        if (loginKey == null) return null;
        String key = loginKey.trim();
        if (key.isEmpty()) return null;
        try {
            return jdbc.queryForObject(
                    "SELECT TOP 1 id FROM core.users WHERE username = ? OR email = ?",
                    Long.class,
                    key,
                    key
            );
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    public String getPasswordHash(long userId) {
        try {
            return jdbc.queryForObject(
                    "SELECT password_hash FROM core.user_credentials WHERE user_id = ?",
                    String.class,
                    userId
            );
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    public String getUsername(long userId) {
        try {
            return jdbc.queryForObject(
                    "SELECT username FROM core.users WHERE id = ?",
                    String.class,
                    userId
            );
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    /**
     * Convenience overload for callers holding a boxed ID.
     * Eclipse sometimes reports an unresolved method if only the primitive overload exists.
     */
    public String getUsername(Long userId) {
        if (userId == null) return null;
        return getUsername(userId.longValue());
    }

    public Long getChipWalletId(long userId) {
        try {
            return jdbc.queryForObject(
                    "SELECT TOP 1 id FROM wallet.wallets WHERE user_id = ? AND currency_code = N'CHIP'",
                    Long.class,
                    userId
            );
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    public void updateLastLogin(long userId) {
        jdbc.update("UPDATE core.users SET last_login_at = SYSUTCDATETIME() WHERE id = ?", userId);
    }
}
