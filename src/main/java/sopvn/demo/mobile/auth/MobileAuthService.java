package sopvn.demo.mobile.auth;


import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.PersistenceContext;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.auth.dto.RegisterForm;
import sopvn.demo.auth.exception.DuplicateUserException;
import sopvn.demo.auth.exception.ActiveLoginExistsException;
import sopvn.demo.auth.service.AuthService;
import sopvn.demo.auth.service.SingleLoginSessionService;
import sopvn.demo.auth.rbac.AdminAccessPolicy;
import sopvn.demo.mobile.auth.dto.MobileAuthResponse;
import sopvn.demo.mobile.auth.dto.MobileLoginRequest;
import sopvn.demo.mobile.auth.dto.MobileRefreshRequest;
import sopvn.demo.mobile.auth.dto.MobileRegisterRequest;
import sopvn.demo.mobile.auth.dto.MobileUserProfile;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class MobileAuthService {

    private static final long ACCESS_TOKEN_SECONDS = 12 * 60 * 60;
    private static final long REFRESH_TOKEN_DAYS = 30;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final AuthService webAuthService;
    private final SingleLoginSessionService singleLoginSessionService;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Map<UUID, Long> validatedSessionsUntil = new ConcurrentHashMap<>();
    private static final long SESSION_DB_CHECK_INTERVAL_MS = 15_000L;

    @PersistenceContext
    private EntityManager em;

    @Value("${mobile.auth.jwt-secret:CasinoSimPlatform-Mobile-Dev-Secret-Change-Me}")
    private String jwtSecret;

    public MobileAuthService(AuthService webAuthService,
                             SingleLoginSessionService singleLoginSessionService) {
        this.webAuthService = webAuthService;
        this.singleLoginSessionService = singleLoginSessionService;
    }

    @Transactional
    public MobileAuthResponse register(MobileRegisterRequest request, HttpServletRequest httpRequest) {
        validateRegister(request);

        RegisterForm form = new RegisterForm();
        form.setUsername(trim(request.username()));
        form.setEmail(trim(request.email()));
        form.setPhone(trim(request.phone()));
        form.setPassword(request.password());
        form.setConfirmPassword(request.confirmPassword());

        long userId;
        try {
            userId = webAuthService.register(form, httpRequest);
        } catch (DuplicateUserException ex) {
            throw new MobileAuthException(409, ex.getMessage());
        } catch (IllegalArgumentException ex) {
            throw new MobileAuthException(422, safeMessage(ex, "Dữ liệu đăng ký chưa hợp lệ."));
        } catch (Exception ex) {
            throw new MobileAuthException(500, "Không thể đăng ký lúc này. Vui lòng thử lại.");
        }

        writeSecurityEvent(userId, "MOBILE_REGISTER", clientIp(httpRequest), userAgent(httpRequest));
        return issueSessionForUser(userId, request.deviceFingerprint(), request.platform(), httpRequest);
    }

    @Transactional
    public MobileAuthResponse login(MobileLoginRequest request, HttpServletRequest httpRequest) {
        String loginKey = trim(request.loginKey());
        String password = request.password();
        if (loginKey == null || loginKey.isBlank() || password == null || password.isBlank()) {
            writeSecurityEvent(null, "MOBILE_LOGIN_FAILED", clientIp(httpRequest), userAgent(httpRequest));
            throw new MobileAuthException(422, "Vui lòng nhập tài khoản và mật khẩu.");
        }

        MobileUserRow user = findUserByLoginKey(loginKey);
        if (user == null) {
            writeSecurityEvent(null, "MOBILE_LOGIN_FAILED", clientIp(httpRequest), userAgent(httpRequest));
            throw new MobileAuthException(401, "Sai tài khoản hoặc mật khẩu.");
        }

        String passwordHash = getPasswordHash(user.id());
        if (passwordHash == null || !passwordEncoder.matches(password, passwordHash)) {
            writeSecurityEvent(user.id(), "MOBILE_LOGIN_FAILED", clientIp(httpRequest), userAgent(httpRequest));
            throw new MobileAuthException(401, "Sai tài khoản hoặc mật khẩu.");
        }

        if (!"ACTIVE".equalsIgnoreCase(nullToEmpty(user.status()))) {
            writeSecurityEvent(user.id(), "MOBILE_LOGIN_BLOCKED", clientIp(httpRequest), userAgent(httpRequest));
            throw new MobileAuthException(403, "Tài khoản đang bị khóa hoặc không còn hoạt động.");
        }

        String roleCode = AdminAccessPolicy.normalizeRole(findPrimaryRoleCode(user.id()));
        if (!AdminAccessPolicy.isClientRole(roleCode)) {
            writeSecurityEvent(user.id(), "MOBILE_LOGIN_ROLE_BLOCKED", clientIp(httpRequest), userAgent(httpRequest));
            throw new MobileAuthException(403, "Tài khoản quản trị nội bộ chỉ đăng nhập trên website Admin.");
        }

        MobileAuthResponse response = issueSessionForUser(
                user.id(), request.deviceFingerprint(), request.platform(), httpRequest);
        em.createNativeQuery("UPDATE core.users SET last_login_at = SYSUTCDATETIME() WHERE id = ?")
                .setParameter(1, user.id())
                .executeUpdate();
        writeSecurityEvent(user.id(), "MOBILE_LOGIN", clientIp(httpRequest), userAgent(httpRequest));
        return response;
    }

    @Transactional
    public MobileAuthResponse refresh(MobileRefreshRequest request, HttpServletRequest httpRequest) {
        String refreshToken = request == null ? null : request.normalizedRefreshToken();
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new MobileAuthException(401, "Thiếu refresh token.");
        }

        String tokenHash = sha256(refreshToken);
        RefreshRow row = findActiveRefreshToken(tokenHash);
        if (row == null) {
            throw new MobileAuthException(401, "Refresh token không hợp lệ hoặc đã bị thu hồi.");
        }

        if (!"ACTIVE".equalsIgnoreCase(nullToEmpty(row.userStatus()))) {
            revokeRefreshToken(tokenHash);
            singleLoginSessionService.releaseMobile(row.userId(), row.sessionId());
            writeSecurityEvent(row.userId(), "MOBILE_REFRESH_BLOCKED", clientIp(httpRequest), userAgent(httpRequest));
            throw new MobileAuthException(403, "Tài khoản đang bị khóa hoặc không còn hoạt động.");
        }
        if (!AdminAccessPolicy.isClientRole(row.roleCode())) {
            revokeRefreshToken(tokenHash);
            singleLoginSessionService.releaseMobile(row.userId(), row.sessionId());
            writeSecurityEvent(row.userId(), "MOBILE_REFRESH_ROLE_BLOCKED", clientIp(httpRequest), userAgent(httpRequest));
            throw new MobileAuthException(403, "Tài khoản quản trị nội bộ chỉ đăng nhập trên website Admin.");
        }
        if (!singleLoginSessionService.touchOrReclaimMobile(row.userId(), row.sessionId(), row.deviceId())) {
            revokeRefreshToken(tokenHash);
            throw new MobileAuthException(401, "Phiên đăng nhập đã hết hạn hoặc bị thu hồi. Vui lòng đăng nhập lại.");
        }

        validatedSessionsUntil.put(row.sessionId(), System.currentTimeMillis() + SESSION_DB_CHECK_INTERVAL_MS);
        touchDevice(row.deviceId(), request.platform(), httpRequest);
        writeSecurityEvent(row.userId(), "MOBILE_REFRESH", clientIp(httpRequest), userAgent(httpRequest));
        return rotateTokenPair(row.userId(), row.deviceId(), row.roleCode(), row.sessionId(), tokenHash);
    }

    @Transactional
    public void logout(MobileRefreshRequest request,
                       String authorizationHeader,
                       HttpServletRequest httpRequest) {
        String refreshToken = request == null ? null : request.normalizedRefreshToken();
        Long userId = null;
        UUID sessionId = null;
        String tokenHash = null;

        // Ưu tiên session id trong access token của chính request logout. Đây là
        // mã phiên ổn định và ngăn một request logout cũ vô tình thu hồi phiên mới
        // khi refresh token đã được xoay hoặc client vừa đăng nhập lại.
        if (authorizationHeader != null && !authorizationHeader.isBlank()) {
            try {
                AccessClaims claims = readSignedAccessClaimsForLogout(authorizationHeader);
                userId = claims.userId();
                sessionId = claims.sessionId();
            } catch (MobileAuthException ignored) {
                // Access token có thể đã hết hạn. Khi đó mới dùng refresh token
                // làm phương án dự phòng để logout vẫn idempotent.
            }
        }

        if (refreshToken != null && !refreshToken.isBlank()) {
            tokenHash = sha256(refreshToken);
            RefreshSessionRow row = findRefreshSessionByHash(tokenHash);
            if (row != null) {
                if (userId == null || sessionId == null) {
                    userId = row.userId();
                    sessionId = row.sessionId();
                }
                // Nếu access token và refresh token không cùng phiên, tuyệt đối
                // không dùng refresh token trong body để đổi mục tiêu logout.
            }
        }

        if (sessionId != null && userId != null) {
            revokeRefreshSession(sessionId, userId);
            singleLoginSessionService.releaseMobile(userId, sessionId);
            validatedSessionsUntil.remove(sessionId);
        } else if (tokenHash != null) {
            // Trường hợp client cũ chỉ gửi refresh token.
            revokeRefreshToken(tokenHash);
        }

        em.flush();
        writeSecurityEvent(userId, "MOBILE_LOGOUT", clientIp(httpRequest), userAgent(httpRequest));
    }

    @Transactional
    public MobileUserProfile me(String authorizationHeader) {
        AccessClaims claims = validateAccessToken(authorizationHeader);
        MobileUserRow row = findUserById(claims.userId());
        if (row == null) {
            throw new MobileAuthException(401, "Phiên đăng nhập không hợp lệ.");
        }
        if (!"ACTIVE".equalsIgnoreCase(nullToEmpty(row.status()))) {
            throw new MobileAuthException(403, "Tài khoản đang bị khóa hoặc không còn hoạt động.");
        }
        String roleCode = AdminAccessPolicy.normalizeRole(findPrimaryRoleCode(row.id()));
        if (!AdminAccessPolicy.isClientRole(roleCode)) {
            throw new MobileAuthException(403, "Tài khoản quản trị nội bộ không sử dụng ứng dụng người chơi.");
        }
        return toProfile(row, roleCode);
    }

    /**
     * Parses a signed access token only to identify the session being logged out.
     * Unlike validateAccessToken(), this method never touches active_login_sessions
     * and never checks the refresh-token row. That makes a late logout harmless to
     * a newer session created immediately afterwards on the same physical device.
     */
    private AccessClaims readSignedAccessClaimsForLogout(String authorizationHeader) {
        String token = bearerToken(authorizationHeader);
        if (token == null) {
            throw new MobileAuthException(401, "Thiếu access token.");
        }

        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            throw new MobileAuthException(401, "Access token không hợp lệ.");
        }

        String signedContent = parts[0] + "." + parts[1];
        String expectedSig = hmacSha256(signedContent);
        if (!MessageDigest.isEqual(expectedSig.getBytes(StandardCharsets.UTF_8),
                parts[2].getBytes(StandardCharsets.UTF_8))) {
            throw new MobileAuthException(401, "Access token không hợp lệ.");
        }

        try {
            String payloadJson = new String(
                    Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
            @SuppressWarnings("unchecked")
            Map<String, Object> payload = objectMapper.readValue(payloadJson, Map.class);
            long userId = asLong(payload.get("sub"));
            String role = String.valueOf(payload.getOrDefault("role", "PLAYER"));
            String deviceIdText = String.valueOf(payload.getOrDefault("device", ""));
            String sessionIdText = String.valueOf(payload.getOrDefault("sid", ""));
            UUID deviceId = deviceIdText.isBlank() ? null : UUID.fromString(deviceIdText);
            UUID sessionId = sessionIdText.isBlank() ? null : UUID.fromString(sessionIdText);
            if (sessionId == null) {
                throw new MobileAuthException(401, "Access token không chứa mã phiên.");
            }
            return new AccessClaims(userId, role, deviceId, sessionId);
        } catch (MobileAuthException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new MobileAuthException(401, "Access token không hợp lệ.");
        }
    }

    @Transactional
    public AccessClaims validateAccessToken(String authorizationHeader) {
        String token = bearerToken(authorizationHeader);
        if (token == null) {
            throw new MobileAuthException(401, "Thiếu access token.");
        }

        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            throw new MobileAuthException(401, "Access token không hợp lệ.");
        }

        String signedContent = parts[0] + "." + parts[1];
        String expectedSig = hmacSha256(signedContent);
        if (!MessageDigest.isEqual(expectedSig.getBytes(StandardCharsets.UTF_8), parts[2].getBytes(StandardCharsets.UTF_8))) {
            throw new MobileAuthException(401, "Access token không hợp lệ.");
        }

        try {
            String payloadJson = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
            @SuppressWarnings("unchecked")
            Map<String, Object> payload = objectMapper.readValue(payloadJson, Map.class);
            long exp = asLong(payload.get("exp"));
            if (Instant.now().getEpochSecond() >= exp) {
                throw new MobileAuthException(401, "Access token đã hết hạn.");
            }
            long userId = asLong(payload.get("sub"));
            String role = String.valueOf(payload.getOrDefault("role", "PLAYER"));
            String deviceIdText = String.valueOf(payload.getOrDefault("device", ""));
            String sessionIdText = String.valueOf(payload.getOrDefault("sid", ""));
            UUID deviceId = deviceIdText.isBlank() ? null : UUID.fromString(deviceIdText);
            UUID sessionId = sessionIdText.isBlank() ? null : UUID.fromString(sessionIdText);
            if (sessionId == null) {
                throw new MobileAuthException(401, "Phiên đăng nhập đã hết hạn hoặc bị thu hồi. Vui lòng đăng nhập lại.");
            }

            long nowMs = System.currentTimeMillis();
            long validUntil = validatedSessionsUntil.getOrDefault(sessionId, 0L);
            if (nowMs >= validUntil) {
                if (!isRefreshSessionActive(sessionId, userId, deviceId)
                        || !singleLoginSessionService.touchOrReclaimMobile(userId, sessionId, deviceId)) {
                    validatedSessionsUntil.remove(sessionId);
                    throw new MobileAuthException(401, "Phiên đăng nhập đã hết hạn hoặc bị thu hồi. Vui lòng đăng nhập lại.");
                }
                if (deviceId != null) {
                    em.createNativeQuery("UPDATE core.user_devices SET last_seen_at=SYSUTCDATETIME() WHERE id=? AND status=N'ACTIVE'")
                            .setParameter(1, deviceId)
                            .executeUpdate();
                }
                validatedSessionsUntil.put(sessionId, nowMs + SESSION_DB_CHECK_INTERVAL_MS);
            }
            return new AccessClaims(userId, role, deviceId, sessionId);
        } catch (MobileAuthException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new MobileAuthException(401, "Access token không hợp lệ.");
        }
    }

    private MobileAuthResponse issueSessionForUser(long userId, String requestedFingerprint, String requestedPlatform, HttpServletRequest request) {
        String roleCode = AdminAccessPolicy.normalizeRole(findPrimaryRoleCode(userId));
        if (!AdminAccessPolicy.isClientRole(roleCode)) {
            throw new MobileAuthException(403, "Tài khoản quản trị nội bộ chỉ đăng nhập trên website Admin.");
        }
        UUID deviceId = ensureDevice(userId, requestedFingerprint, requestedPlatform, request);
        UUID sessionId = UUID.randomUUID();
        try {
            singleLoginSessionService.claimMobile(userId, sessionId, deviceId);
            MobileAuthResponse response = createInitialTokenPair(userId, deviceId, roleCode, sessionId);
            validatedSessionsUntil.put(sessionId, System.currentTimeMillis() + SESSION_DB_CHECK_INTERVAL_MS);
            return response;
        } catch (ActiveLoginExistsException ex) {
            throw new MobileAuthException(409, ex.getMessage());
        } catch (RuntimeException ex) {
            singleLoginSessionService.releaseMobile(userId, sessionId);
            throw ex;
        }
    }

    private MobileAuthResponse createInitialTokenPair(long userId, UUID deviceId, String roleCode, UUID sessionId) {
        TokenBundle bundle = buildTokenBundle(userId, deviceId, roleCode, sessionId);
        em.createNativeQuery("""
                INSERT INTO core.refresh_tokens(id, user_id, token_hash, expires_at, revoked_at, device_id, created_at)
                VALUES (?, ?, ?, ?, NULL, ?, SYSUTCDATETIME())
                """)
                .setParameter(1, sessionId)
                .setParameter(2, userId)
                .setParameter(3, bundle.refreshHash())
                .setParameter(4, LocalDateTime.ofInstant(bundle.refreshExpiresAt().toInstant(), ZoneOffset.UTC))
                .setParameter(5, deviceId)
                .executeUpdate();
        em.flush();
        return bundle.response();
    }

    private MobileAuthResponse rotateTokenPair(long userId,
                                               UUID deviceId,
                                               String roleCode,
                                               UUID sessionId,
                                               String oldTokenHash) {
        TokenBundle bundle = buildTokenBundle(userId, deviceId, roleCode, sessionId);
        int updated = em.createNativeQuery("""
                UPDATE core.refresh_tokens
                SET token_hash = ?, expires_at = ?, revoked_at = NULL, device_id = ?
                WHERE id = ? AND user_id = ? AND token_hash = ? AND revoked_at IS NULL
                """)
                .setParameter(1, bundle.refreshHash())
                .setParameter(2, LocalDateTime.ofInstant(bundle.refreshExpiresAt().toInstant(), ZoneOffset.UTC))
                .setParameter(3, deviceId)
                .setParameter(4, sessionId)
                .setParameter(5, userId)
                .setParameter(6, oldTokenHash)
                .executeUpdate();
        if (updated != 1) {
            throw new MobileAuthException(401, "Refresh token đã được sử dụng hoặc bị thu hồi.");
        }
        return bundle.response();
    }

    private TokenBundle buildTokenBundle(long userId, UUID deviceId, String roleCode, UUID sessionId) {
        MobileUserRow row = findUserById(userId);
        if (row == null) {
            throw new MobileAuthException(401, "Không tìm thấy tài khoản.");
        }
        String safeRole = AdminAccessPolicy.normalizeRole(roleCode);
        if (safeRole == null) {
            safeRole = AdminAccessPolicy.PLAYER;
        }
        if (!AdminAccessPolicy.isClientRole(safeRole)) {
            throw new MobileAuthException(403, "Tài khoản quản trị nội bộ chỉ đăng nhập trên website Admin.");
        }
        OffsetDateTime accessExpiresAt = OffsetDateTime.now(ZoneOffset.UTC).plusSeconds(ACCESS_TOKEN_SECONDS);
        String accessToken = createAccessToken(row, safeRole, deviceId, sessionId, accessExpiresAt.toInstant());
        String refreshToken = randomToken();
        String refreshHash = sha256(refreshToken);
        OffsetDateTime refreshExpiresAt = OffsetDateTime.now(ZoneOffset.UTC).plusDays(REFRESH_TOKEN_DAYS);
        MobileAuthResponse response = MobileAuthResponse.of(
                accessToken,
                refreshToken,
                ACCESS_TOKEN_SECONDS,
                accessExpiresAt,
                deviceId,
                toProfile(row, safeRole)
        );
        return new TokenBundle(response, refreshHash, refreshExpiresAt);
    }

    private String createAccessToken(MobileUserRow user, String roleCode, UUID deviceId, UUID sessionId, Instant expiresAt) {
        try {
            Map<String, Object> header = Map.of("alg", "HS256", "typ", "JWT");
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("sub", user.id());
            payload.put("username", user.username());
            payload.put("role", roleCode);
            payload.put("device", deviceId == null ? "" : deviceId.toString());
            payload.put("sid", sessionId == null ? "" : sessionId.toString());
            payload.put("iat", Instant.now().getEpochSecond());
            payload.put("exp", expiresAt.getEpochSecond());

            String headerPart = base64Url(objectMapper.writeValueAsBytes(header));
            String payloadPart = base64Url(objectMapper.writeValueAsBytes(payload));
            String signed = headerPart + "." + payloadPart;
            return signed + "." + hmacSha256(signed);
        } catch (Exception ex) {
            throw new MobileAuthException(500, "Không thể tạo access token.");
        }
    }

    private UUID ensureDevice(long userId, String requestedFingerprint, String requestedPlatform, HttpServletRequest request) {
        String fingerprint = normalizeFingerprint(requestedFingerprint, request);
        String platform = normalizePlatform(requestedPlatform, request);

        DeviceRow existing = findDevice(userId, fingerprint);

        // Khi chạy Flutter Web bằng `flutter run -d chrome`, mỗi lần chạy thường
        // dùng một localhost port khác. localStorage/secure-storage vì vậy sinh
        // fingerprint mới dù vẫn là đúng Chrome trên cùng máy. Chỉ trong môi
        // trường loopback development, tái sử dụng thiết bị WEB gần nhất để phiên
        // mồ côi của lần chạy trước không chặn đăng nhập lại. Production không đi
        // qua nhánh này.
        if (existing == null && "WEB".equals(platform) && isLocalDevelopmentRequest(request)) {
            existing = findMostRecentActiveWebDevice(userId);
            if (existing != null) {
                em.createNativeQuery("""
                        UPDATE core.user_devices
                        SET device_fingerprint=?, platform=N'WEB', last_seen_at=SYSUTCDATETIME()
                        WHERE id=? AND user_id=? AND status=N'ACTIVE'
                        """)
                        .setParameter(1, fingerprint)
                        .setParameter(2, existing.id())
                        .setParameter(3, userId)
                        .executeUpdate();
            }
        }

        if (existing != null) {
            if ("BLOCKED".equalsIgnoreCase(nullToEmpty(existing.status()))) {
                writeSecurityEvent(userId, "MOBILE_DEVICE_BLOCKED", clientIp(request), userAgent(request));
                throw new MobileAuthException(403, "Thiết bị này đã bị khóa. Vui lòng đăng nhập bằng thiết bị khác hoặc liên hệ hỗ trợ.");
            }

            em.createNativeQuery("""
                    UPDATE core.user_devices
                    SET platform = ?, last_seen_at = SYSUTCDATETIME(), status = COALESCE(NULLIF(status, ''), N'ACTIVE')
                    WHERE id = ? AND user_id = ?
                    """)
                    .setParameter(1, platform)
                    .setParameter(2, existing.id())
                    .setParameter(3, userId)
                    .executeUpdate();
            return existing.id();
        }

        UUID deviceId = UUID.randomUUID();
        em.createNativeQuery("""
                INSERT INTO core.user_devices(id, user_id, device_fingerprint, platform, last_seen_at, created_at, status)
                VALUES (?, ?, ?, ?, SYSUTCDATETIME(), SYSUTCDATETIME(), N'ACTIVE')
                """)
                .setParameter(1, deviceId)
                .setParameter(2, userId)
                .setParameter(3, fingerprint)
                .setParameter(4, platform)
                .executeUpdate();
        return deviceId;
    }

    private void touchDevice(UUID deviceId, String requestedPlatform, HttpServletRequest request) {
        if (deviceId == null) {
            return;
        }
        em.createNativeQuery("""
                UPDATE core.user_devices
                SET platform = COALESCE(NULLIF(?, ''), platform), last_seen_at = SYSUTCDATETIME()
                WHERE id = ? AND status = N'ACTIVE'
                """)
                .setParameter(1, normalizePlatform(requestedPlatform, request))
                .setParameter(2, deviceId)
                .executeUpdate();
    }

    private DeviceRow findMostRecentActiveWebDevice(long userId) {
        try {
            Object[] row = (Object[]) em.createNativeQuery("""
                            SELECT TOP 1 d.id, d.status
                            FROM core.user_devices d
                            LEFT JOIN core.active_login_sessions als
                              ON als.user_id=d.user_id AND als.device_id=d.id AND als.channel=N'MOBILE'
                            WHERE d.user_id=? AND d.platform=N'WEB' AND d.status=N'ACTIVE'
                            ORDER BY CASE WHEN als.user_id IS NOT NULL THEN 0 ELSE 1 END,
                                     d.last_seen_at DESC, d.created_at DESC
                            """)
                    .setParameter(1, userId)
                    .getSingleResult();
            return new DeviceRow(uuidFrom(row[0]), str(row[1]));
        } catch (NoResultException ex) {
            return null;
        }
    }

    private boolean isLocalDevelopmentRequest(HttpServletRequest request) {
        if (request == null) return false;
        String remote = nullToEmpty(request.getRemoteAddr()).toLowerCase();
        if (remote.equals("127.0.0.1") || remote.equals("::1")
                || remote.equals("0:0:0:0:0:0:0:1")) {
            return true;
        }
        String origin = nullToEmpty(request.getHeader("Origin")).toLowerCase();
        String referer = nullToEmpty(request.getHeader("Referer")).toLowerCase();
        return origin.startsWith("http://localhost:")
                || origin.startsWith("http://127.0.0.1:")
                || referer.startsWith("http://localhost:")
                || referer.startsWith("http://127.0.0.1:");
    }

    private DeviceRow findDevice(long userId, String fingerprint) {
        try {
            Object[] row = (Object[]) em.createNativeQuery("""
                            SELECT TOP 1 id, status
                            FROM core.user_devices
                            WHERE user_id = ? AND device_fingerprint = ?
                            ORDER BY last_seen_at DESC
                            """)
                    .setParameter(1, userId)
                    .setParameter(2, fingerprint)
                    .getSingleResult();
            return new DeviceRow(uuidFrom(row[0]), str(row[1]));
        } catch (NoResultException ex) {
            return null;
        }
    }

    private RefreshRow findActiveRefreshToken(String tokenHash) {
        try {
            Object[] row = (Object[]) em.createNativeQuery("""
                            SELECT TOP 1 rt.id, rt.user_id, rt.device_id, u.status, COALESCE(r.code, N'PLAYER') AS role_code
                            FROM core.refresh_tokens rt
                            JOIN core.users u ON u.id = rt.user_id
                            LEFT JOIN core.user_devices d ON d.id = rt.device_id
                            OUTER APPLY (
                                SELECT TOP 1 r2.code
                                FROM core.user_roles ur
                                JOIN core.roles r2 ON r2.id = ur.role_id
                                WHERE ur.user_id = u.id
                                ORDER BY CASE UPPER(r2.code)
                                    WHEN N'SYS_ADMIN' THEN 1
                                    WHEN N'CORE_ADMIN' THEN 2
                                    WHEN N'ADMIN_AUDITOR' THEN 3
                                    WHEN N'GAME_MANAGER' THEN 4
                                    WHEN N'PAYMENT_ADMIN' THEN 5
                                    WHEN N'PROMO_MANAGER' THEN 6
                                    WHEN N'RISK_ANALYST' THEN 7
                                    WHEN N'SUPPORT_AGENT' THEN 8
                                    WHEN N'WALLET_ADMIN' THEN 9
                                    WHEN N'MARKETING_ADMIN' THEN 10
                                    WHEN N'CMS_ADMIN' THEN 10
                                    WHEN N'PLAYER' THEN 11 ELSE 99 END, ur.role_id ASC
                            ) r
                            WHERE rt.token_hash = ?
                              AND rt.revoked_at IS NULL
                              AND rt.expires_at > SYSUTCDATETIME()
                              AND (rt.device_id IS NULL OR d.status = N'ACTIVE')
                            """)
                    .setParameter(1, tokenHash)
                    .getSingleResult();
            return new RefreshRow(
                    uuidFrom(row[0]),
                    ((Number) row[1]).longValue(),
                    uuidFrom(row[2]),
                    str(row[3]),
                    str(row[4])
            );
        } catch (NoResultException ex) {
            return null;
        }
    }

    private void revokeRefreshToken(String tokenHash) {
        em.createNativeQuery("""
                UPDATE core.refresh_tokens
                SET revoked_at = SYSUTCDATETIME()
                WHERE token_hash = ? AND revoked_at IS NULL
                """)
                .setParameter(1, tokenHash)
                .executeUpdate();
    }


    private void revokeRefreshSession(UUID sessionId, long userId) {
        em.createNativeQuery("""
                UPDATE core.refresh_tokens
                SET revoked_at = COALESCE(revoked_at, SYSUTCDATETIME())
                WHERE id = ? AND user_id = ?
                """)
                .setParameter(1, sessionId)
                .setParameter(2, userId)
                .executeUpdate();
    }

    private RefreshSessionRow findRefreshSessionByHash(String tokenHash) {
        try {
            Object[] row = (Object[]) em.createNativeQuery(
                            "SELECT TOP 1 id, user_id FROM core.refresh_tokens WHERE token_hash = ?")
                    .setParameter(1, tokenHash)
                    .getSingleResult();
            return new RefreshSessionRow(uuidFrom(row[0]), ((Number) row[1]).longValue());
        } catch (NoResultException ex) {
            return null;
        }
    }

    private boolean isRefreshSessionActive(UUID sessionId, long userId, UUID deviceId) {
        if (sessionId == null) {
            return false;
        }
        String sql = """
                SELECT COUNT(1)
                FROM core.refresh_tokens
                WHERE id = ? AND user_id = ? AND revoked_at IS NULL
                  AND expires_at > SYSUTCDATETIME()
                """;
        if (deviceId != null) {
            sql += " AND device_id = ?";
        }
        var query = em.createNativeQuery(sql)
                .setParameter(1, sessionId)
                .setParameter(2, userId);
        if (deviceId != null) {
            query.setParameter(3, deviceId);
        }
        Number count = (Number) query.getSingleResult();
        return count != null && count.longValue() > 0;
    }

    private MobileUserRow findUserByLoginKey(String loginKey) {
        try {
            Object[] row = (Object[]) em.createNativeQuery("""
                            SELECT TOP 1 id, username, email, phone, status, last_login_at
                            FROM core.users
                            WHERE username = ? OR email = ? OR phone = ?
                            """)
                    .setParameter(1, loginKey)
                    .setParameter(2, loginKey)
                    .setParameter(3, loginKey)
                    .getSingleResult();
            return toUserRow(row);
        } catch (NoResultException ex) {
            return null;
        }
    }

    private MobileUserRow findUserById(long userId) {
        try {
            Object[] row = (Object[]) em.createNativeQuery("""
                            SELECT TOP 1 id, username, email, phone, status, last_login_at
                            FROM core.users
                            WHERE id = ?
                            """)
                    .setParameter(1, userId)
                    .getSingleResult();
            return toUserRow(row);
        } catch (NoResultException ex) {
            return null;
        }
    }

    private MobileUserRow toUserRow(Object[] row) {
        return new MobileUserRow(
                ((Number) row[0]).longValue(),
                str(row[1]),
                str(row[2]),
                str(row[3]),
                str(row[4]),
                toOffset(row[5])
        );
    }

    private MobileUserProfile toProfile(MobileUserRow row, String roleCode) {
        return new MobileUserProfile(
                row.id(),
                row.username(),
                row.email(),
                row.phone(),
                row.status(),
                roleCode == null || roleCode.isBlank() ? "PLAYER" : roleCode,
                row.lastLoginAt()
        );
    }

    private String getPasswordHash(long userId) {
        try {
            Object value = em.createNativeQuery("SELECT password_hash FROM core.user_credentials WHERE user_id = ?")
                    .setParameter(1, userId)
                    .getSingleResult();
            return value == null ? null : String.valueOf(value);
        } catch (NoResultException ex) {
            return null;
        }
    }

    private String findPrimaryRoleCode(long userId) {
        try {
            Object value = em.createNativeQuery("""
                            SELECT TOP 1 r.code
                            FROM core.user_roles ur
                            JOIN core.roles r ON r.id = ur.role_id
                            WHERE ur.user_id = ?
                            ORDER BY CASE UPPER(r.code)
                                WHEN N'SYS_ADMIN' THEN 1
                                WHEN N'CORE_ADMIN' THEN 2
                                WHEN N'ADMIN_AUDITOR' THEN 3
                                WHEN N'GAME_MANAGER' THEN 4
                                WHEN N'PAYMENT_ADMIN' THEN 5
                                WHEN N'PROMO_MANAGER' THEN 6
                                WHEN N'RISK_ANALYST' THEN 7
                                WHEN N'SUPPORT_AGENT' THEN 8
                                WHEN N'WALLET_ADMIN' THEN 9
                                WHEN N'MARKETING_ADMIN' THEN 10
                                WHEN N'CMS_ADMIN' THEN 10
                                WHEN N'PLAYER' THEN 11 ELSE 99 END, ur.role_id ASC
                            """)
                    .setParameter(1, userId)
                    .getSingleResult();
            return value == null ? AdminAccessPolicy.PLAYER : AdminAccessPolicy.normalizeRole(String.valueOf(value));
        } catch (NoResultException ex) {
            return AdminAccessPolicy.PLAYER;
        }
    }

    private void writeSecurityEvent(Long userId, String type, String ip, String userAgent) {
        if (userId == null) {
            em.createNativeQuery("""
                    INSERT INTO core.security_events(type, ip, user_agent, created_at)
                    VALUES (?, ?, ?, SYSUTCDATETIME())
                    """)
                    .setParameter(1, type)
                    .setParameter(2, ip)
                    .setParameter(3, userAgent)
                    .executeUpdate();
            return;
        }

        em.createNativeQuery("""
                INSERT INTO core.security_events(user_id, type, ip, user_agent, created_at)
                VALUES (?, ?, ?, ?, SYSUTCDATETIME())
                """)
                .setParameter(1, userId)
                .setParameter(2, type)
                .setParameter(3, ip)
                .setParameter(4, userAgent)
                .executeUpdate();
    }

    private void validateRegister(MobileRegisterRequest request) {
        String username = trim(request.username());
        String password = request.password();
        String confirmPassword = request.confirmPassword();
        String email = trim(request.email());
        String phone = trim(request.phone());

        if (username == null || !username.matches("^[a-zA-Z0-9_]{3,50}$")) {
            throw new MobileAuthException(422, "Username phải từ 3 đến 50 ký tự và chỉ chứa chữ, số hoặc dấu gạch dưới.");
        }
        if (email != null && !email.isBlank() && !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new MobileAuthException(422, "Email không hợp lệ.");
        }
        if (phone != null && !phone.isBlank() && !phone.matches("^[0-9+\\-() ]{6,20}$")) {
            throw new MobileAuthException(422, "Số điện thoại không hợp lệ.");
        }
        if (password == null || password.length() < 6 || password.length() > 72) {
            throw new MobileAuthException(422, "Mật khẩu phải từ 6 đến 72 ký tự.");
        }
        if (!password.equals(confirmPassword)) {
            throw new MobileAuthException(422, "Mật khẩu nhập lại không khớp.");
        }
    }

    private String normalizeFingerprint(String requestedFingerprint, HttpServletRequest request) {
        String fromBody = trim(requestedFingerprint);
        String fromHeader = request == null ? null : trim(request.getHeader("X-Device-Fingerprint"));
        String raw = fromBody != null && !fromBody.isBlank() ? fromBody : fromHeader;

        if (raw == null || raw.isBlank()) {
            raw = "mobile:" + nullToEmpty(userAgent(request)) + ":" + nullToEmpty(clientIp(request));
        }

        // sha256() ở project này trả Base64 URL-safe không padding, thường dài 43 ký tự.
        // Không được substring(0, 64) cố định vì sẽ lỗi với chuỗi ngắn hơn 64.
        String hashed = sha256(raw);
        return hashed.length() > 128 ? hashed.substring(0, 128) : hashed;
    }

    private String normalizePlatform(String requestedPlatform, HttpServletRequest request) {
        String raw = trim(requestedPlatform);
        if (raw == null || raw.isBlank()) {
            raw = request == null ? null : trim(request.getHeader("X-Device-Platform"));
        }
        if (raw == null || raw.isBlank()) {
            String ua = nullToEmpty(userAgent(request)).toLowerCase();
            if (ua.contains("iphone") || ua.contains("ios")) return "IOS";
            if (ua.contains("android")) return "ANDROID";
            return "WEB";
        }
        raw = raw.toUpperCase();
        if (raw.contains("ANDROID")) return "ANDROID";
        if (raw.contains("IOS") || raw.contains("IPHONE")) return "IOS";
        return "WEB";
    }

    private UUID uuidFrom(Object value) {
        if (value == null) return null;
        if (value instanceof UUID uuid) return uuid;
        return UUID.fromString(String.valueOf(value));
    }

    private String bearerToken(String authorizationHeader) {
        if (authorizationHeader == null || authorizationHeader.isBlank()) return null;
        String prefix = "Bearer ";
        if (!authorizationHeader.regionMatches(true, 0, prefix, 0, prefix.length())) return null;
        return authorizationHeader.substring(prefix.length()).trim();
    }

    private String randomToken() {
        byte[] bytes = new byte[48];
        SECURE_RANDOM.nextBytes(bytes);
        return base64Url(bytes);
    }

    private String sha256(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return base64Url(digest.digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("Không thể hash token", ex);
        }
    }

    private String hmacSha256(String text) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(jwtSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return base64Url(mac.doFinal(text.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("Không thể ký token", ex);
        }
    }

    private String base64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String clientIp(HttpServletRequest request) {
        if (request == null) return null;
        String forwarded = trim(request.getHeader("X-Forwarded-For"));
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private String userAgent(HttpServletRequest request) {
        return request == null ? null : request.getHeader("User-Agent");
    }

    private String safeMessage(Exception ex, String fallback) {
        return ex.getMessage() == null || ex.getMessage().isBlank() ? fallback : ex.getMessage();
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private long asLong(Object value) {
        if (value instanceof Number number) return number.longValue();
        return Long.parseLong(String.valueOf(value));
    }

    private OffsetDateTime toOffset(Object value) {
        if (value == null) return null;
        if (value instanceof java.sql.Timestamp ts) {
            return ts.toInstant().atOffset(ZoneOffset.UTC);
        }
        if (value instanceof LocalDateTime ldt) {
            return ldt.atOffset(ZoneOffset.UTC);
        }
        return null;
    }

    private record MobileUserRow(
            long id,
            String username,
            String email,
            String phone,
            String status,
            OffsetDateTime lastLoginAt
    ) {}

    private record RefreshRow(
            UUID sessionId,
            long userId,
            UUID deviceId,
            String userStatus,
            String roleCode
    ) {}

    private record RefreshSessionRow(
            UUID sessionId,
            long userId
    ) {}

    private record TokenBundle(
            MobileAuthResponse response,
            String refreshHash,
            OffsetDateTime refreshExpiresAt
    ) {}

    private record DeviceRow(
            UUID id,
            String status
    ) {}

    public record AccessClaims(
            long userId,
            String roleCode,
            UUID deviceId,
            UUID sessionId
    ) {}
}