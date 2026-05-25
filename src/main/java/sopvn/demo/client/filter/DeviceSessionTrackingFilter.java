package sopvn.demo.client.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.client.service.ActiveSessionRegistry;
import sopvn.demo.client.service.UserDeviceService;

import java.io.IOException;
import java.util.UUID;

@Component
public class DeviceSessionTrackingFilter extends OncePerRequestFilter {

    private static final String DEVICE_ID_ATTR = "CURRENT_DEVICE_ID";
    private static final String DEVICE_TRACK_LAST_ATTR = "DEVICE_TRACK_LAST";
    private static final long TOUCH_INTERVAL_MS = 30_000L;

    private final UserDeviceService userDeviceService;
    private final ActiveSessionRegistry activeSessionRegistry;

    public DeviceSessionTrackingFilter(UserDeviceService userDeviceService,
                                       ActiveSessionRegistry activeSessionRegistry) {
        this.userDeviceService = userDeviceService;
        this.activeSessionRegistry = activeSessionRegistry;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            HttpSession session = request.getSession(false);

            if (session != null) {
                Long userId = AuthSession.getUserId(session);

                if (userId != null) {
                    UUID deviceId = (UUID) session.getAttribute(DEVICE_ID_ATTR);

                    long now = System.currentTimeMillis();
                    Long last = (Long) session.getAttribute(DEVICE_TRACK_LAST_ATTR);

                    if (deviceId == null || last == null || now - last >= TOUCH_INTERVAL_MS) {
                        deviceId = userDeviceService.touchDevice(userId, request);
                        session.setAttribute(DEVICE_ID_ATTR, deviceId);
                        session.setAttribute(DEVICE_TRACK_LAST_ATTR, now);
                    }

                    activeSessionRegistry.register(deviceId, session);
                }
            }
        } catch (Exception ignored) {
        }

        filterChain.doFilter(request, response);
    }
}