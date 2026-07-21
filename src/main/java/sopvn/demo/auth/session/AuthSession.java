package sopvn.demo.auth.session;

import jakarta.servlet.http.HttpSession;
import sopvn.demo.auth.rbac.AdminAccessPolicy;

public final class AuthSession {

    private AuthSession() {}

    public static final String SESSION_AUTH_USER_ID = "AUTH_USER_ID";
    public static final String SESSION_AUTH_ROLE_CODE = "AUTH_ROLE_CODE";

    public static Long getUserId(HttpSession session) {
        if (session == null) return null;
        Object v = session.getAttribute(SESSION_AUTH_USER_ID);
        if (v instanceof Number n) return n.longValue();
        return null;
    }

    public static void setUserId(HttpSession session, long userId) {
        session.setAttribute(SESSION_AUTH_USER_ID, userId);
    }

    public static String getRoleCode(HttpSession session) {
        if (session == null) return null;
        Object v = session.getAttribute(SESSION_AUTH_ROLE_CODE);
        return v == null ? null : AdminAccessPolicy.normalizeRole(String.valueOf(v));
    }

    public static void setRoleCode(HttpSession session, String roleCode) {
        String normalized = AdminAccessPolicy.normalizeRole(roleCode);
        if (normalized == null) {
            session.removeAttribute(SESSION_AUTH_ROLE_CODE);
            return;
        }
        session.setAttribute(SESSION_AUTH_ROLE_CODE, normalized);
    }

    public static boolean isClientRole(String roleCode) {
        return AdminAccessPolicy.isClientRole(roleCode);
    }

    public static boolean isAdminRole(String roleCode) {
        return AdminAccessPolicy.isInternalAdminRole(roleCode);
    }

    public static boolean isKnownRole(String roleCode) {
        return AdminAccessPolicy.isKnownRole(roleCode);
    }

    public static void clear(HttpSession session) {
        if (session != null) {
            session.removeAttribute(SESSION_AUTH_USER_ID);
            session.removeAttribute(SESSION_AUTH_ROLE_CODE);
        }
    }
}
