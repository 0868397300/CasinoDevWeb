package sopvn.demo.client.service;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class ActiveSessionRegistry {

    private final ConcurrentHashMap<UUID, Set<String>> deviceSessions = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, HttpSession> sessions = new ConcurrentHashMap<>();

    public void register(UUID deviceId, HttpSession session) {
        if (deviceId == null || session == null) {
            return;
        }

        String sessionId = session.getId();

        sessions.put(sessionId, session);
        deviceSessions
                .computeIfAbsent(deviceId, key -> ConcurrentHashMap.newKeySet())
                .add(sessionId);
    }

    public boolean isDeviceActive(UUID deviceId) {
        if (deviceId == null) {
            return false;
        }

        Set<String> ids = deviceSessions.get(deviceId);

        if (ids == null || ids.isEmpty()) {
            return false;
        }

        ids.removeIf(id -> !sessions.containsKey(id));
        return !ids.isEmpty();
    }

    public int invalidateDevices(List<UUID> deviceIds, String currentSessionId) {
        if (deviceIds == null || deviceIds.isEmpty()) {
            return 0;
        }

        int count = 0;

        for (UUID deviceId : deviceIds) {
            Set<String> ids = deviceSessions.get(deviceId);

            if (ids == null || ids.isEmpty()) {
                continue;
            }

            for (String sessionId : ids) {
                if (sessionId == null || sessionId.equals(currentSessionId)) {
                    continue;
                }

                HttpSession session = sessions.remove(sessionId);

                if (session != null) {
                    try {
                        session.invalidate();
                        count++;
                    } catch (IllegalStateException ignored) {
                    }
                }
            }

            ids.removeIf(id -> !sessions.containsKey(id));
        }

        return count;
    }

    public int invalidateAllByUserDevices(List<UUID> deviceIds, String currentSessionId) {
        return invalidateDevices(deviceIds, currentSessionId);
    }

    public void unregister(String sessionId) {
        if (sessionId == null) {
            return;
        }

        sessions.remove(sessionId);

        for (Set<String> ids : deviceSessions.values()) {
            ids.remove(sessionId);
        }
    }
}