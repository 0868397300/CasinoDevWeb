package sopvn.demo.client.service;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.client.viewmodel.UserDeviceRowVm;
import sopvn.demo.client.viewmodel.UserDevicesVm;
import sopvn.demo.core.entity.UserDeviceEntity;
import sopvn.demo.core.entity.UserEntity;
import sopvn.demo.core.repository.UserDeviceRepository;
import sopvn.demo.payment.service.WithdrawClientService;
import sopvn.demo.payment.dto.WithdrawPasswordVerificationResult;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class UserDeviceService {

    private final UserDeviceRepository userDeviceRepository;
    private final ActiveSessionRegistry activeSessionRegistry;
    private final WithdrawClientService withdrawClientService;

    public UserDeviceService(UserDeviceRepository userDeviceRepository,
                             ActiveSessionRegistry activeSessionRegistry,
                             WithdrawClientService withdrawClientService) {
        this.userDeviceRepository = userDeviceRepository;
        this.activeSessionRegistry = activeSessionRegistry;
        this.withdrawClientService = withdrawClientService;
    }

    @Transactional
    public UUID touchDevice(Long userId, HttpServletRequest request) {
        if (userId == null) {
            return null;
        }

        String fingerprint = buildFingerprint(request);
        String platform = detectPlatform(request);
        LocalDateTime now = LocalDateTime.now();

        UserDeviceEntity device = userDeviceRepository
                .findByUserIdAndDeviceFingerprint(userId, fingerprint)
                .orElseGet(() -> {
                    UserDeviceEntity created = new UserDeviceEntity();

                    UserEntity user = new UserEntity();
                    user.setId(userId);

                    created.setUser(user);
                    created.setDeviceFingerprint(fingerprint);
                    created.setPlatform(platform);
                    created.setCreatedAt(now);
                    created.setLastSeenAt(now);
                    created.setStatus("ACTIVE");
                    return created;
                });

        device.setPlatform(platform);
        device.setLastSeenAt(now);

        if (device.getCreatedAt() == null) {
            device.setCreatedAt(now);
        }

        if (device.getStatus() == null || device.getStatus().isBlank()) {
            device.setStatus("ACTIVE");
        }

        userDeviceRepository.save(device);
        return device.getId();
    }

    @Transactional
    public UserDevicesVm build(Long userId, HttpServletRequest request) {
        String currentFingerprint = buildFingerprint(request);

        touchDevice(userId, request);

        List<UserDeviceRowVm> rows = userDeviceRepository
                .findByUserIdOrderByLastSeenAtDesc(userId)
                .stream()
                .map(device -> toRow(device, currentFingerprint))
                .toList();

        long web = userDeviceRepository.countByUserIdAndPlatform(userId, "WEB");
        long android = userDeviceRepository.countByUserIdAndPlatform(userId, "ANDROID");
        long ios = userDeviceRepository.countByUserIdAndPlatform(userId, "IOS");
        long total = userDeviceRepository.countByUserId(userId);
        long other = Math.max(0, total - web - android - ios);

        return new UserDevicesVm(rows, total, web, android, ios, other);
    }

    @Transactional(readOnly = true)
    public List<UUID> findAllDeviceIds(Long userId) {
        return userDeviceRepository.findByUserIdOrderByLastSeenAtDesc(userId)
                .stream()
                .map(UserDeviceEntity::getId)
                .toList();
    }

    @Transactional
    public LogoutDeviceResult logoutSelectedDevices(Long userId,
                                                    List<UUID> deviceIds,
                                                    HttpServletRequest request,
                                                    String securityPassword) {
        verifyDeviceLogoutPassword(userId, securityPassword);

        if (userId == null) {
            throw new IllegalArgumentException("You are not logged in.");
        }

        if (deviceIds == null || deviceIds.isEmpty()) {
            throw new IllegalArgumentException("Please select at least one device.");
        }

        String currentFingerprint = buildFingerprint(request);
        boolean currentSelected = false;

        for (UUID deviceId : deviceIds) {
            if (deviceId == null) {
                continue;
            }

            UserDeviceEntity device = userDeviceRepository
                    .findByIdAndUserId(deviceId, userId)
                    .orElseThrow(() -> new IllegalArgumentException("The device is invalid or does not belong to your account."));

            String fp = device.getDeviceFingerprint() == null ? "" : device.getDeviceFingerprint();

            if (fp.equals(currentFingerprint)) {
                currentSelected = true;
            }
        }

        int revoked = userDeviceRepository.revokeTokensByDeviceIds(userId, deviceIds);

        return new LogoutDeviceResult(revoked, currentSelected);
    }

    @Transactional
    public LogoutDeviceResult logoutAllDevices(Long userId, String securityPassword) {
        verifyDeviceLogoutPassword(userId, securityPassword);

        if (userId == null) {
            throw new IllegalArgumentException("You are not logged in.");
        }

        int revoked = userDeviceRepository.revokeAllTokensByUserId(userId);
        return new LogoutDeviceResult(revoked, true);
    }

    @Transactional
    public void verifyDeviceLogoutPassword(Long userId, String securityPassword) {
        if (userId == null) {
            throw new IllegalArgumentException("You are not logged in.");
        }

        String pin = securityPassword == null ? "" : securityPassword.trim();

        if (!pin.matches("\\d{6}")) {
            throw new IllegalArgumentException("Please enter your 6-digit withdrawal password to verify this action.");
        }

        WithdrawPasswordVerificationResult result =
                withdrawClientService.verifyWithdrawPassword(userId, pin);

        if (!result.success()) {
            throw new IllegalArgumentException(result.message());
        }
    }

    public String buildFingerprint(HttpServletRequest request) {
        String userAgent = header(request, "User-Agent");
        String acceptLanguage = header(request, "Accept-Language");
        String secPlatform = header(request, "Sec-CH-UA-Platform");

        String raw = normalize(userAgent) + "|" + normalize(acceptLanguage) + "|" + normalize(secPlatform);
        return sha256(raw);
    }

    public String detectPlatform(HttpServletRequest request) {
        String ua = header(request, "User-Agent").toLowerCase(Locale.ROOT);

        if (ua.contains("android")) {
            return "ANDROID";
        }

        if (ua.contains("iphone") || ua.contains("ipad") || ua.contains("ios")) {
            return "IOS";
        }

        return "WEB";
    }

    private UserDeviceRowVm toRow(UserDeviceEntity device, String currentFingerprint) {
        String platform = device.getPlatform() == null ? "WEB" : device.getPlatform().trim().toUpperCase(Locale.ROOT);
        String fp = device.getDeviceFingerprint() == null ? "" : device.getDeviceFingerprint();

        long activeTokenCount = 0L;

        if (device.getId() != null && device.getUser() != null && device.getUser().getId() != null) {
            activeTokenCount = userDeviceRepository.countActiveTokens(
                    device.getUser().getId(),
                    device.getId()
            );
        }

        boolean sessionActive = activeSessionRegistry.isDeviceActive(device.getId());
        long displayActiveCount = Math.max(activeTokenCount, sessionActive ? 1L : 0L);

        return new UserDeviceRowVm(
                device.getId(),
                platform,
                platformLabel(platform),
                platformIcon(platform),
                platformClass(platform),
                deviceName(platform, fp),
                shortFingerprint(fp),
                device.getLastSeenAt(),
                device.getCreatedAt(),
                fp.equals(currentFingerprint),
                displayActiveCount
        );
    }

    private String platformLabel(String platform) {
        return switch (platform) {
            case "ANDROID" -> "Android";
            case "IOS" -> "iOS";
            case "WEB" -> "Web";
            default -> "Other device";
        };
    }

    private String platformIcon(String platform) {
        return switch (platform) {
            case "ANDROID" -> "🤖";
            case "IOS" -> "📱";
            case "WEB" -> "💻";
            default -> "🖥️";
        };
    }

    private String platformClass(String platform) {
        return switch (platform) {
            case "ANDROID" -> "is-android";
            case "IOS" -> "is-ios";
            case "WEB" -> "is-web";
            default -> "is-other";
        };
    }

    private String deviceName(String platform, String fingerprint) {
        String label = platformLabel(platform);
        String shortFp = shortFingerprint(fingerprint);
        return label + " • " + shortFp;
    }

    private String shortFingerprint(String fingerprint) {
        if (fingerprint == null || fingerprint.isBlank()) {
            return "UNKNOWN";
        }

        String clean = fingerprint.trim();

        if (clean.length() <= 12) {
            return clean.toUpperCase(Locale.ROOT);
        }

        return clean.substring(0, 6).toUpperCase(Locale.ROOT) + "..." +
                clean.substring(clean.length() - 6).toUpperCase(Locale.ROOT);
    }

    private String header(HttpServletRequest request, String name) {
        if (request == null) {
            return "";
        }

        String value = request.getHeader(name);
        return value == null ? "" : value;
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private String sha256(String raw) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (Exception ex) {
            return Integer.toHexString(raw.hashCode());
        }
    }

    public record LogoutDeviceResult(int revokedTokenCount, boolean currentDeviceAffected) {
    }
}