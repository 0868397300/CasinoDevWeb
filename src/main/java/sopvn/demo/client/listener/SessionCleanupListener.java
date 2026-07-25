package sopvn.demo.client.listener;

import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionListener;
import org.springframework.stereotype.Component;
import sopvn.demo.auth.service.SingleLoginSessionService;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.client.service.ActiveSessionRegistry;

@Component
public class SessionCleanupListener implements HttpSessionListener {

    private final ActiveSessionRegistry activeSessionRegistry;
    private final SingleLoginSessionService singleLoginSessionService;

    public SessionCleanupListener(ActiveSessionRegistry activeSessionRegistry,
                                  SingleLoginSessionService singleLoginSessionService) {
        this.activeSessionRegistry = activeSessionRegistry;
        this.singleLoginSessionService = singleLoginSessionService;
    }

    @Override
    public void sessionDestroyed(HttpSessionEvent se) {
        if (se == null || se.getSession() == null) {
            return;
        }
        String sessionId = se.getSession().getId();
        Long userId = null;
        try {
            userId = AuthSession.getUserId(se.getSession());
        } catch (IllegalStateException ignored) {
        }
        activeSessionRegistry.unregister(sessionId);
        try {
            singleLoginSessionService.releaseWeb(userId, sessionId);
        } catch (Exception ignored) {
            // Listener chạy cả lúc shutdown; lease server sẽ tự dọn nếu DB đang bận.
        }
    }
}
