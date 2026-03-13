package sopvn.demo.game.service;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.game.dto.DemoContext;
import sopvn.demo.game.repository.GameJdbcRepository;

import java.security.SecureRandom;

@Service
public class DemoIdentityService {

    private static final String SESSION_USER = "DEMO_USER_ID";
    private static final String SESSION_WALLET = "DEMO_WALLET_ID";

    private final GameJdbcRepository repo;
    private final SecureRandom rnd = new SecureRandom();

    public DemoIdentityService(GameJdbcRepository repo) {
        this.repo = repo;
    }

    /**
     * Ensure a demo user + CHIP wallet exist for this browser session.
     * The platform currently has no authentication layer, so this is the simplest safe approach.
     */
    @Transactional
    public DemoContext ensureDemoContext(HttpSession session) {
        Long uid = (Long) session.getAttribute(SESSION_USER);
        Long wid = (Long) session.getAttribute(SESSION_WALLET);

        if (uid == null) {
            String username = "demo" + (1000 + rnd.nextInt(9000));
            uid = repo.ensureDemoUser(username);
            session.setAttribute(SESSION_USER, uid);
        }

        if (wid == null) {
            wid = repo.ensureChipWallet(uid);
            // Give initial chips for quick testing.
            repo.creditInitialChipsIfEmpty(wid, 200_000);
            session.setAttribute(SESSION_WALLET, wid);
        }

        long bal = repo.getChipBalance(wid);
        return new DemoContext(uid, wid, bal);
    }
}
