package sopvn.demo.core.service;

import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import sopvn.demo.auth.session.AuthSession;

/**
 * Central place to read the currently logged-in user id from HttpSession.
 *
 * Requirement: user must login before playing games.
 * If not logged in, {@link #requireUserId(HttpSession)} will throw 401.
 */
@Service
public class PlayerSessionService {

    /**
     * @return current logged-in userId; throws 401 if missing
     */
    public long requireUserId(HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Bạn cần đăng nhập để chơi game.");
        }
        return userId;
    }

    /**
     * @return userId if logged in, otherwise null
     */
    public Long resolveUserIdNullable(HttpSession session) {
        return AuthSession.getUserId(session);
    }
}
