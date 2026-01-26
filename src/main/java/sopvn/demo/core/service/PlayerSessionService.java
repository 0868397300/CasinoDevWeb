package sopvn.demo.core.service;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class PlayerSessionService {

    private static final String SESSION_USER_ID = "DEMO_USER_ID";
    private static final long DEFAULT_START_CHIPS = 200_000L;

    private final WalletService walletService;

    @PersistenceContext
    private EntityManager em;

    public PlayerSessionService(WalletService walletService) {
        this.walletService = walletService;
    }

    /**
     * Project hiện chưa có đăng nhập. Để test gameplay, tạo 1 user demo trong session.
     */
    @Transactional
    public long getOrCreateDemoUserId(HttpSession session) {
        Object v = session.getAttribute(SESSION_USER_ID);
        if (v instanceof Number n) return n.longValue();

        String username = "guest_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);

        Object idObj = em.createNativeQuery(
                        "INSERT INTO core.users(username, status) OUTPUT INSERTED.id VALUES (?, N'ACTIVE')")
                .setParameter(1, username)
                .getSingleResult();
        long userId = ((Number) idObj).longValue();

        // Ensure credentials row (demo) exists
        em.createNativeQuery(
                        "IF NOT EXISTS (SELECT 1 FROM core.user_credentials WHERE user_id=?) " +
                                "INSERT INTO core.user_credentials(user_id, password_hash) VALUES(?, ?)" )
                .setParameter(1, userId)
                .setParameter(2, userId)
                .setParameter(3, "demo")
                .executeUpdate();

        // Assign PLAYER role if exists
        em.createNativeQuery(
                        "INSERT INTO core.user_roles(user_id, role_id) " +
                                "SELECT ?, r.id FROM core.roles r WHERE r.code=N'PLAYER' " +
                                "AND NOT EXISTS (SELECT 1 FROM core.user_roles ur WHERE ur.user_id=? AND ur.role_id=r.id)")
                .setParameter(1, userId)
                .setParameter(2, userId)
                .executeUpdate();

        // Ensure wallet exists + seed some chips
        long walletId = walletService.ensureWallet(userId);
        walletService.credit(walletId, "BONUS", DEFAULT_START_CHIPS, "SYSTEM", 0L, "init-" + userId);

        session.setAttribute(SESSION_USER_ID, userId);
        return userId;
    }
}
