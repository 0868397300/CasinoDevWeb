package sopvn.demo.client.listener;

import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionListener;
import org.springframework.stereotype.Component;
import sopvn.demo.client.service.ActiveSessionRegistry;

@Component
public class SessionCleanupListener implements HttpSessionListener {

    private final ActiveSessionRegistry activeSessionRegistry;

    public SessionCleanupListener(ActiveSessionRegistry activeSessionRegistry) {
        this.activeSessionRegistry = activeSessionRegistry;
    }

    @Override
    public void sessionDestroyed(HttpSessionEvent se) {
        if (se != null && se.getSession() != null) {
            activeSessionRegistry.unregister(se.getSession().getId());
        }
    }
}