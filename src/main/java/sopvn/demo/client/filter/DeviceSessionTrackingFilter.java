package sopvn.demo.client.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import sopvn.demo.auth.service.SingleLoginSessionService;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.client.service.ActiveSessionRegistry;
import sopvn.demo.client.service.UserDeviceService;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Component
public class DeviceSessionTrackingFilter extends OncePerRequestFilter {

    private static final String DEVICE_ID_ATTR = "CURRENT_DEVICE_ID";
    private static final String DEVICE_TRACK_LAST_ATTR = "DEVICE_TRACK_LAST";
    private static final String SINGLE_LOGIN_TOUCH_LAST_ATTR = "SINGLE_LOGIN_TOUCH_LAST";
    private static final long TOUCH_INTERVAL_MS = 15_000L;

    private final UserDeviceService userDeviceService;
    private final ActiveSessionRegistry activeSessionRegistry;
    private final SingleLoginSessionService singleLoginSessionService;

    public DeviceSessionTrackingFilter(UserDeviceService userDeviceService,
                                       ActiveSessionRegistry activeSessionRegistry,
                                       SingleLoginSessionService singleLoginSessionService) {
        this.userDeviceService = userDeviceService;
        this.activeSessionRegistry = activeSessionRegistry;
        this.singleLoginSessionService = singleLoginSessionService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        if (session != null) {
            Long userId = AuthSession.getUserId(session);
            if (userId != null) {
                long now = System.currentTimeMillis();
                boolean adminSession = AuthSession.isAdminRole(AuthSession.getRoleCode(session));

                if (adminSession) {
                    // Admin sessions only end when Logout is clicked or the session is actively revoked.
                    // Do not use the 30-second lease and do not let HttpSession expire due to inactivity.
                    session.setMaxInactiveInterval(-1);
                    session.removeAttribute(SINGLE_LOGIN_TOUCH_LAST_ATTR);
                } else {
                    Long singleTouch = (Long) session.getAttribute(SINGLE_LOGIN_TOUCH_LAST_ATTR);
                    if (singleTouch == null || now - singleTouch >= TOUCH_INTERVAL_MS) {
                        try {
                            boolean active = singleLoginSessionService.touchWeb(userId, session.getId());
                            if (!active) {
                                expireWebSession(request, response, session);
                                return;
                            }
                            session.setAttribute(SINGLE_LOGIN_TOUCH_LAST_ATTR, now);
                        } catch (Exception ex) {
                            // A temporarily busy or unavailable database must not cause the user
                            // to be logged out or create a redirect loop. Try again later.
                            session.setAttribute(SINGLE_LOGIN_TOUCH_LAST_ATTR, now - TOUCH_INTERVAL_MS + 5_000L);
                        }
                    }
                }

                try {
                    UUID deviceId = (UUID) session.getAttribute(DEVICE_ID_ATTR);
                    Long last = (Long) session.getAttribute(DEVICE_TRACK_LAST_ATTR);
                    if (deviceId == null || last == null || now - last >= TOUCH_INTERVAL_MS) {
                        deviceId = userDeviceService.touchDevice(userId, request);
                        session.setAttribute(DEVICE_ID_ATTR, deviceId);
                        session.setAttribute(DEVICE_TRACK_LAST_ATTR, now);
                    }
                    activeSessionRegistry.register(deviceId, session);
                } catch (Exception ignored) {
                    // Device tracking is secondary data and must not break a valid request.
                }
            }
        }

        filterChain.doFilter(request, response);
    }

    private void expireWebSession(HttpServletRequest request,
                                  HttpServletResponse response,
                                  HttpSession session) throws IOException {
        activeSessionRegistry.unregister(session.getId());
        try {
            AuthSession.clear(session);
            session.invalidate();
        } catch (IllegalStateException ignored) {
        }

        String uri = request.getRequestURI();
        if (uri != null && uri.startsWith("/api/")) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"status\":401,\"message\":\"Your login session has expired or been revoked. Please log in again.\"}");
            return;
        }
        response.sendRedirect(request.getContextPath() + "/auth/login?expired=1");
    }
}