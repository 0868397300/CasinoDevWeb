package sopvn.demo.auth.session;

import jakarta.servlet.http.HttpSession;

public final class AuthSession {

    private AuthSession() {}

    public static final String SESSION_AUTH_USER_ID = "AUTH_USER_ID";

    public static Long getUserId(HttpSession session) {
        if (session == null) return null;
        Object v = session.getAttribute(SESSION_AUTH_USER_ID);
        if (v instanceof Number n) return n.longValue();
        return null;
    }

    public static void setUserId(HttpSession session, long userId) {
        session.setAttribute(SESSION_AUTH_USER_ID, userId);
    }

    public static void clear(HttpSession session) {
        if (session != null) {
            session.removeAttribute(SESSION_AUTH_USER_ID);
        }
    }
}
