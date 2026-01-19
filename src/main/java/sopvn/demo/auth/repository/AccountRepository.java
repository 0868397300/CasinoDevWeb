package sopvn.demo.auth.repository;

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
        // SQL Server: return generated key via SCOPE_IDENTITY()
        String sql = """
            INSERT INTO core.users(username, email, phone)
            VALUES (?, NULLIF(?, ''), NULLIF(?, ''));
            SELECT CAST(SCOPE_IDENTITY() AS BIGINT);
        """;
        Long id = jdbc.queryForObject(sql, Long.class, username, email == null ? "" : email.trim(), phone == null ? "" : phone.trim());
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
        // Ensure seed exists even if DB chưa chạy seed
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
        jdbc.update(
                "IF NOT EXISTS (SELECT 1 FROM wallet.wallets WHERE user_id = ? AND currency_code = N'CHIP') " +
                "INSERT INTO wallet.wallets(user_id, currency_code, available_balance, held_balance, lifetime_earned) VALUES(?, N'CHIP', 0, 0, 0)",
                userId, userId
        );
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
}
