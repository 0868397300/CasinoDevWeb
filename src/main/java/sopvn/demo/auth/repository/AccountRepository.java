package sopvn.demo.auth.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Account repository implemented using JPA (native SQL).
 */
@Repository
public class AccountRepository {

    @PersistenceContext
    private EntityManager em;

    @Transactional(readOnly = true)
    public boolean existsUsername(String username) {
        Object v = em.createNativeQuery("SELECT COUNT(1) FROM core.users WHERE username = ?")
                .setParameter(1, username)
                .getSingleResult();
        return v != null && ((Number) v).intValue() > 0;
    }

    @Transactional(readOnly = true)
    public boolean existsEmail(String email) {
        if (email == null || email.isBlank()) return false;
        Object v = em.createNativeQuery("SELECT COUNT(1) FROM core.users WHERE email = ?")
                .setParameter(1, email)
                .getSingleResult();
        return v != null && ((Number) v).intValue() > 0;
    }

    @Transactional(readOnly = true)
    public boolean existsPhone(String phone) {
        if (phone == null || phone.isBlank()) return false;
        Object v = em.createNativeQuery("SELECT COUNT(1) FROM core.users WHERE phone = ?")
                .setParameter(1, phone)
                .getSingleResult();
        return v != null && ((Number) v).intValue() > 0;
    }

    @Transactional
    public long insertUser(String username, String email, String phone) {
        Object idObj = em.createNativeQuery(
                        "INSERT INTO core.users(username, email, phone, status) " +
                                "OUTPUT INSERTED.id " +
                                "VALUES (?, NULLIF(?, ''), NULLIF(?, ''), N'ACTIVE')")
                .setParameter(1, username)
                .setParameter(2, email == null ? "" : email.trim())
                .setParameter(3, phone == null ? "" : phone.trim())
                .getSingleResult();
        if (idObj == null) throw new IllegalStateException("Không thể tạo user (id null)");
        return ((Number) idObj).longValue();
    }

    @Transactional
    public void insertCredentials(long userId, String passwordHash) {
        em.createNativeQuery("INSERT INTO core.user_credentials(user_id, password_hash) VALUES(?, ?)")
                .setParameter(1, userId)
                .setParameter(2, passwordHash)
                .executeUpdate();
    }

    @Transactional
    public long ensureRolePlayerAndGetId() {
        em.createNativeQuery(
                        "IF NOT EXISTS (SELECT 1 FROM core.roles WHERE code = N'PLAYER') " +
                                "INSERT INTO core.roles(code, name) VALUES (N'PLAYER', N'Player')")
                .executeUpdate();
        Object v = em.createNativeQuery("SELECT TOP 1 id FROM core.roles WHERE code = N'PLAYER'")
                .getSingleResult();
        if (v == null) throw new IllegalStateException("Không tìm thấy role PLAYER");
        return ((Number) v).longValue();
    }

    @Transactional
    public void assignRole(long userId, long roleId) {
        em.createNativeQuery(
                        "IF NOT EXISTS (SELECT 1 FROM core.user_roles WHERE user_id = ? AND role_id = ?) " +
                                "INSERT INTO core.user_roles(user_id, role_id) VALUES(?, ?)")
                .setParameter(1, userId)
                .setParameter(2, roleId)
                .setParameter(3, userId)
                .setParameter(4, roleId)
                .executeUpdate();
    }

    @Transactional
    public void createDefaultWallet(long userId) {
        // Prefer stored procedure (idempotent + locking)
        em.createNativeQuery("EXEC wallet.sp_wallet_create_for_user ?")
                .setParameter(1, userId)
                .executeUpdate();
    }

    @Transactional
    public void writeSecurityEvent(Long userId, String type, String ip, String userAgent) {
        em.createNativeQuery(
                        "INSERT INTO core.security_events(user_id, type, ip, user_agent) VALUES(?, ?, ?, ?)")
                .setParameter(1, userId)
                .setParameter(2, type)
                .setParameter(3, ip)
                .setParameter(4, userAgent)
                .executeUpdate();
    }

    @Transactional(readOnly = true)
    public Long findUserIdByLoginKey(String loginKey) {
        if (loginKey == null) return null;
        String key = loginKey.trim();
        if (key.isEmpty()) return null;
        try {
            Object v = em.createNativeQuery(
                            "SELECT TOP 1 id FROM core.users WHERE username = ? OR email = ?")
                    .setParameter(1, key)
                    .setParameter(2, key)
                    .getSingleResult();
            return v == null ? null : ((Number) v).longValue();
        } catch (NoResultException e) {
            return null;
        }
    }


    @Transactional(readOnly = true)
    public String findPrimaryRoleCode(long userId) {
        try {
            Object v = em.createNativeQuery(
                            "SELECT TOP 1 r.code " +
                            "FROM core.user_roles ur " +
                            "JOIN core.roles r ON r.id = ur.role_id " +
                            "WHERE ur.user_id = ? " +
                            "ORDER BY CASE UPPER(r.code) " +
                            "WHEN N'SYS_ADMIN' THEN 1 " +
                            "WHEN N'CORE_ADMIN' THEN 2 " +
                            "WHEN N'ADMIN_AUDITOR' THEN 3 " +
                            "WHEN N'GAME_MANAGER' THEN 4 " +
                            "WHEN N'PAYMENT_ADMIN' THEN 5 " +
                            "WHEN N'PROMO_MANAGER' THEN 6 " +
                            "WHEN N'RISK_ANALYST' THEN 7 " +
                            "WHEN N'SUPPORT_AGENT' THEN 8 " +
                            "WHEN N'WALLET_ADMIN' THEN 9 " +
                            "WHEN N'MARKETING_ADMIN' THEN 10 " +
                            "WHEN N'CMS_ADMIN' THEN 10 " +
                            "WHEN N'PLAYER' THEN 11 ELSE 99 END, ur.role_id ASC")
                    .setParameter(1, userId)
                    .getSingleResult();
            return v == null ? null : String.valueOf(v);
        } catch (NoResultException e) {
            return null;
        }
    }

    @Transactional(readOnly = true)
    public String getPasswordHash(long userId) {
        try {
            Object v = em.createNativeQuery(
                            "SELECT password_hash FROM core.user_credentials WHERE user_id = ?")
                    .setParameter(1, userId)
                    .getSingleResult();
            return v == null ? null : String.valueOf(v);
        } catch (NoResultException e) {
            return null;
        }
    }

    @Transactional(readOnly = true)
    public String getUsername(long userId) {
        try {
            Object v = em.createNativeQuery("SELECT username FROM core.users WHERE id = ?")
                    .setParameter(1, userId)
                    .getSingleResult();
            return v == null ? null : String.valueOf(v);
        } catch (NoResultException e) {
            return null;
        }
    }

    /**
     * Convenience overload for callers holding a boxed ID.
     */
    public String getUsername(Long userId) {
        if (userId == null) return null;
        return getUsername(userId.longValue());
    }

    @Transactional(readOnly = true)
    public Long getChipWalletId(long userId) {
        try {
            Object v = em.createNativeQuery(
                            "SELECT TOP 1 id FROM wallet.wallets WHERE user_id = ? AND currency_code = N'CHIP'")
                    .setParameter(1, userId)
                    .getSingleResult();
            return v == null ? null : ((Number) v).longValue();
        } catch (NoResultException e) {
            return null;
        }
    }

    @Transactional
    public void updateLastLogin(long userId) {
        em.createNativeQuery("UPDATE core.users SET last_login_at = SYSUTCDATETIME() WHERE id = ?")
                .setParameter(1, userId)
                .executeUpdate();
    }
}
