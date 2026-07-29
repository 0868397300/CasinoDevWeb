package sopvn.demo.client.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.client.viewmodel.SecurityEventRowVm;
import sopvn.demo.client.viewmodel.SecurityHistoryVm;
import sopvn.demo.core.entity.SecurityEventEntity;
import sopvn.demo.core.repository.SecurityEventRepository;
import sopvn.demo.core.web.ClientIpResolver;

import java.util.List;
import java.util.Locale;

@Service
public class SecurityHistoryService {

    private static final int MIN_SIZE = 10;
    private static final int MAX_SIZE = 50;

    private final SecurityEventRepository securityEventRepository;

    public SecurityHistoryService(SecurityEventRepository securityEventRepository) {
        this.securityEventRepository = securityEventRepository;
    }

    @Transactional(readOnly = true)
    public SecurityHistoryVm build(Long userId, String type, String q, Integer page, Integer size) {
        String normalizedType = normalizeType(type);
        String normalizedQ = q == null ? "" : q.trim();
        int safeSize = normalizeSize(size);
        int safePage = Math.max(1, page == null ? 1 : page);

        Pageable pageable = PageRequest.of(
                safePage - 1,
                safeSize,
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id"))
        );

        Page<SecurityEventEntity> data = securityEventRepository.searchByUser(userId, normalizedType, normalizedQ, pageable);

        int totalPages = Math.max(1, data.getTotalPages());
        if (safePage > totalPages) {
            safePage = totalPages;
            pageable = PageRequest.of(
                    safePage - 1,
                    safeSize,
                    Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id"))
            );
            data = securityEventRepository.searchByUser(userId, normalizedType, normalizedQ, pageable);
        }

        List<SecurityEventRowVm> rows = data.getContent()
                .stream()
                .map(this::toRow)
                .toList();

        return new SecurityHistoryVm(
                rows,
                normalizedType,
                normalizedQ,
                safePage,
                safeSize,
                data.getTotalElements(),
                totalPages,
                securityEventRepository.countByUserAndType(userId, "LOGIN"),
                securityEventRepository.countByUserAndType(userId, "REGISTER"),
                securityEventRepository.countPasswordEvents(userId),
                securityEventRepository.countOtherEvents(userId)
        );
    }

    private SecurityEventRowVm toRow(SecurityEventEntity event) {
        String type = event.getType() == null ? "OTHER" : event.getType().trim().toUpperCase(Locale.ROOT);

        return new SecurityEventRowVm(
                event.getId(),
                type,
                labelOf(type),
                classOf(type),
                blankToDash(ClientIpResolver.normalize(event.getIp())),
                parseDevice(event.getUserAgent()),
                blankToDash(event.getUserAgent()),
                event.getCreatedAt()
        );
    }

    private String normalizeType(String type) {
        if (type == null || type.isBlank()) return "ALL";

        String t = type.trim().toUpperCase(Locale.ROOT);
        return switch (t) {
            case "LOGIN", "REGISTER", "PASSWORD", "OTHER" -> t;
            default -> "ALL";
        };
    }

    private int normalizeSize(Integer size) {
        int s = size == null ? 20 : size;
        if (s < MIN_SIZE) return MIN_SIZE;
        return Math.min(s, MAX_SIZE);
    }

    private String labelOf(String type) {
        return switch (type) {
            case "LOGIN" -> "Login";
            case "REGISTER" -> "Registration";
            case "PASSWORD_CHANGE", "PASSWORD_RESET", "CHANGE_PASSWORD" -> "Password Change";
            case "WITHDRAW_PASSWORD", "WITHDRAW_PIN_CHANGE" -> "Withdrawal Password Change";
            case "LOGOUT" -> "Logout";
            default -> "Security";
        };
    }

    private String classOf(String type) {
        if ("LOGIN".equals(type)) return "is-login";
        if ("REGISTER".equals(type)) return "is-register";
        if (type.contains("PASSWORD") || type.contains("PIN")) return "is-password";
        return "is-other";
    }

    private String parseDevice(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) {
            return "Unknown device";
        }

        String ua = userAgent.toLowerCase(Locale.ROOT);

        String os;
        if (ua.contains("windows")) os = "Windows";
        else if (ua.contains("android")) os = "Android";
        else if (ua.contains("iphone") || ua.contains("ipad") || ua.contains("ios")) os = "iOS";
        else if (ua.contains("mac os") || ua.contains("macintosh")) os = "macOS";
        else if (ua.contains("linux")) os = "Linux";
        else os = "Other device";

        String browser;
        if (ua.contains("edg/")) browser = "Edge";
        else if (ua.contains("opr/") || ua.contains("opera")) browser = "Opera";
        else if (ua.contains("firefox/")) browser = "Firefox";
        else if (ua.contains("chrome/") || ua.contains("chromium/")) browser = "Chrome";
        else if (ua.contains("safari/")) browser = "Safari";
        else browser = "Other browser";

        return os + " • " + browser;
    }

    private String blankToDash(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }
}