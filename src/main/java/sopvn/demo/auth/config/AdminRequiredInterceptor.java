package sopvn.demo.auth.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import sopvn.demo.auth.session.AuthSession;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Component
public class AdminRequiredInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        HttpSession session = request.getSession(false);
        Long uid = AuthSession.getUserId(session);
        if (uid == null) {
            String uri = request.getRequestURI();
            String qs = request.getQueryString();
            String full = (qs == null || qs.isBlank()) ? uri : (uri + "?" + qs);
            String next = URLEncoder.encode(full, StandardCharsets.UTF_8);
            response.sendRedirect(request.getContextPath() + "/auth/login?requireLogin=1&next=" + next);
            return false;
        }

        String roleCode = AuthSession.getRoleCode(session);
        if (AuthSession.isAdminRole(roleCode)) {
            return true;
        }

        if (request.getRequestURI().startsWith(request.getContextPath() + "/api/")) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
        } else {
            response.sendRedirect(request.getContextPath() + "/");
        }
        return false;
    }
}
