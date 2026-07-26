package sopvn.demo.core.web;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Đọc IP thật từ proxy headers và chuẩn hóa địa chỉ loopback IPv6 để trang
 * lịch sử bảo mật hiển thị dễ hiểu. Không tự tin cậy chuỗi proxy thứ hai;
 * chỉ lấy địa chỉ client đầu tiên do reverse proxy chuyển vào.
 */
public final class ClientIpResolver {

    private ClientIpResolver() {
    }

    public static String resolve(HttpServletRequest request) {
        if (request == null) {
            return null;
        }

        String candidate = firstForwarded(request.getHeader("X-Forwarded-For"));
        if (isBlank(candidate)) {
            candidate = trim(request.getHeader("X-Real-IP"));
        }
        if (isBlank(candidate)) {
            candidate = trim(request.getRemoteAddr());
        }
        return normalize(candidate);
    }

    public static String normalize(String value) {
        String ip = trim(value);
        if (isBlank(ip)) {
            return null;
        }

        if ("::1".equals(ip) || "0:0:0:0:0:0:0:1".equals(ip)) {
            return "127.0.0.1";
        }

        String lower = ip.toLowerCase();
        if (lower.startsWith("::ffff:")) {
            String mapped = ip.substring(7);
            return isBlank(mapped) ? ip : mapped;
        }
        if (lower.startsWith("0:0:0:0:0:ffff:")) {
            String mapped = ip.substring("0:0:0:0:0:ffff:".length());
            return isBlank(mapped) ? ip : mapped;
        }
        return ip;
    }

    private static String firstForwarded(String value) {
        String v = trim(value);
        if (isBlank(v)) {
            return null;
        }
        int comma = v.indexOf(',');
        return normalize(comma >= 0 ? v.substring(0, comma) : v);
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
