package sopvn.demo.core.service;

import jakarta.servlet.http.HttpSession;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;

import java.sql.PreparedStatement;
import java.util.Objects;
import java.util.UUID;

@Service
public class PlayerSessionService {

    private static final String SESSION_USER_ID = "DEMO_USER_ID";
    private static final long DEFAULT_START_CHIPS = 200_000L;

    private final JdbcTemplate jdbc;
    private final WalletService walletService;

    public PlayerSessionService(JdbcTemplate jdbc, WalletService walletService) {
        this.jdbc = jdbc;
        this.walletService = walletService;
    }

    /**
     * Project hiện chưa có đăng nhập. Để test gameplay, tạo 1 user demo trong session.
     */
    public long getOrCreateDemoUserId(HttpSession session) {
        Object v = session.getAttribute(SESSION_USER_ID);
        if (v instanceof Number n) return n.longValue();

        String username = "guest_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);

        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                "INSERT INTO core.users(username, status) VALUES (?, N'ACTIVE')",
                new String[]{"id"}
            );
            ps.setString(1, username);
            return ps;
        }, kh);

        long userId = Objects.requireNonNull(kh.getKey()).longValue();

        // Ensure wallet exists + seed some chips
        long walletId = walletService.ensureWallet(userId);
        walletService.credit(walletId, "BONUS", DEFAULT_START_CHIPS, "SYSTEM", 0L, "init-" + userId);

        session.setAttribute(SESSION_USER_ID, userId);
        return userId;
    }
}
