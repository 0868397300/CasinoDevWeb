package sopvn.demo.auth.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import sopvn.demo.auth.rbac.AdminAccessPolicy;
import sopvn.demo.auth.session.AuthSession;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Component
public class AdminRequiredInterceptor implements HandlerInterceptor {

    public static final String ACCESS_DENIED_FLASH = "ADMIN_ACCESS_DENIED_FLASH";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        HttpSession session = request.getSession(false);
        Long uid = AuthSession.getUserId(session);
        String path = requestPath(request);

        // Static files under /admin are UI assets, not protected admin functions.
        // Returning true here prevents the interceptor from redirecting JS/CSS requests
        // to an HTML page, which would cause "Unexpected token '<'" in the browser.
        if (isAdminStaticAsset(path)) {
            return true;
        }

        if (uid == null) {
            String qs = request.getQueryString();
            String full = (qs == null || qs.isBlank()) ? path : (path + "?" + qs);
            String next = URLEncoder.encode(full, StandardCharsets.UTF_8);
            response.sendRedirect(request.getContextPath() + "/auth/login?requireLogin=1&next=" + next);
            return false;
        }

        String roleCode = AuthSession.getRoleCode(session);
        if (!AuthSession.isAdminRole(roleCode)) {
            if (path.startsWith("/api/")) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN,
                        "Tài khoản này không có quyền truy cập API quản trị.");
            } else {
                HttpSession activeSession = request.getSession(true);
                activeSession.setAttribute(ACCESS_DENIED_FLASH,
                        "Bạn không có quyền truy cập khu vực quản trị.");
                response.sendRedirect(request.getContextPath() + "/");
            }
            return false;
        }

        if (AdminAccessPolicy.canAccessPath(roleCode, path)) {
            return true;
        }

        if (path.startsWith("/api/")) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN,
                    "Vai trò hiện tại không được truy cập chức năng quản trị này.");
            return false;
        }

        String requiredRole = AdminAccessPolicy.requiredRoleForPath(path);
        String requiredName = requiredRole == null
                ? "quyền quản trị phù hợp"
                : AdminAccessPolicy.displayName(requiredRole);

        HttpSession activeSession = request.getSession(true);
        activeSession.setAttribute(
                ACCESS_DENIED_FLASH,
                "Bạn không có quyền truy cập chức năng này. Chức năng yêu cầu vai trò "
                        + requiredName + "."
        );

        response.sendRedirect(resolveSafeReturnUrl(request, roleCode));
        return false;
    }

    private String resolveSafeReturnUrl(HttpServletRequest request, String roleCode) {
        String contextPath = request.getContextPath() == null ? "" : request.getContextPath();
        String fallback = contextPath + AdminAccessPolicy.defaultLandingPath(roleCode);
        String referer = request.getHeader("Referer");

        if (referer == null || referer.isBlank()) {
            return fallback;
        }

        try {
            URI uri = URI.create(referer);
            String host = request.getServerName();
            if (uri.getHost() != null && !uri.getHost().equalsIgnoreCase(host)) {
                return fallback;
            }

            String path = uri.getPath();
            if (path == null || !path.startsWith(contextPath + "/admin")) {
                return fallback;
            }

            String attemptedPath = requestPath(request);
            String normalizedRefererPath = contextPath.isBlank()
                    ? path
                    : path.substring(contextPath.length());
            if (normalizedRefererPath.equals(attemptedPath)) {
                return fallback;
            }

            String query = uri.getRawQuery();
            return query == null || query.isBlank() ? path : path + "?" + query;
        } catch (IllegalArgumentException ex) {
            return fallback;
        }
    }

    private boolean isAdminStaticAsset(String path) {
        if (path == null) {
            return false;
        }
        return path.startsWith("/admin/js/")
                || path.startsWith("/admin/css/")
                || path.startsWith("/admin/vendors/")
                || path.startsWith("/admin/images/")
                || path.startsWith("/admin/fonts/")
                || path.startsWith("/admin/scss/");
    }

    private String requestPath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isBlank() && uri.startsWith(contextPath)) {
            return uri.substring(contextPath.length());
        }
        return uri;
    }
}
