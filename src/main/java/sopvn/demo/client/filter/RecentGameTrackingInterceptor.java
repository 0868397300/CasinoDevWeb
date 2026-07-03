package sopvn.demo.client.filter;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.client.repository.UserRecentGameRepository;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class RecentGameTrackingInterceptor implements HandlerInterceptor {

    private static final Pattern NORMAL_GAME = Pattern.compile("^/games/([^/]+)/play(?:/.*)?$");
    private final UserRecentGameRepository repository;

    public RecentGameTrackingInterceptor(UserRecentGameRepository repository) {
        this.repository = repository;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        Long userId = AuthSession.getUserId(request.getSession(false));
        if (userId == null) return true;

        String code = resolveGameCode(request.getRequestURI(), request.getContextPath());
        if (code != null) repository.touchByCode(userId, code);
        return true;
    }

    private String resolveGameCode(String requestUri, String contextPath) {
        String path = requestUri == null ? "" : requestUri;
        if (contextPath != null && !contextPath.isBlank() && path.startsWith(contextPath)) {
            path = path.substring(contextPath.length());
        }
        return switch (path) {
            case "/gamedt/hilo" -> "HILO_DT_01";
            case "/gamedt/plinko" -> "PLINKO_DT_01";
            case "/gamedt/mines" -> "MINES_DT_01";
            case "/gamedt/jewel" -> "JEWEL_DT_01";
            default -> {
                Matcher matcher = NORMAL_GAME.matcher(path);
                yield matcher.matches() ? matcher.group(1) : null;
            }
        };
    }
}
