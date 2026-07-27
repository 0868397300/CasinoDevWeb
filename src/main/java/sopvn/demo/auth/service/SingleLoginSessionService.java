package sopvn.demo.auth.service;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.auth.exception.ActiveLoginExistsException;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Khóa đăng nhập dùng chung cho website và mobile.
 *
 * Thiết kế của bản này cố ý không dựa vào unload/pagehide vì trình duyệt không
 * phân biệt đáng tin cậy giữa đóng tab, reload, đổi trang và chuyển sang VNPay.
 * Phiên được duy trì bằng lease + heartbeat. Khi mở lại trên đúng thiết bị,
 * phiên cũ được thay ngay; thiết bị khác vẫn bị chặn cho tới khi lease hết.
 */
@Service
public class SingleLoginSessionService {

    private static final Logger log = LoggerFactory.getLogger(SingleLoginSessionService.class);

    public static final String CHANNEL_WEB = "WEB";
    public static final String CHANNEL_MOBILE = "MOBILE";

    /** Heartbeat web chạy mỗi 10 giây; lease ngắn để nhả khóa khi đóng trình duyệt. */
    private static final int WEB_LEASE_SECONDS = 30;
    /** Lease mobile ngắn; app đang mở gia hạn bằng heartbeat, app bị tắt sẽ nhả khóa nhanh. */
    private static final int MOBILE_LEASE_SECONDS = 30;

    private final JdbcTemplate jdbcTemplate;

    public SingleLoginSessionService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @PostConstruct
    public void ensureSchema() {
        jdbcTemplate.execute("""
                IF OBJECT_ID(N'core.active_login_sessions', N'U') IS NULL
                BEGIN
                    CREATE TABLE core.active_login_sessions (
                        user_id BIGINT NOT NULL,
                        session_key NVARCHAR(128) NOT NULL,
                        channel NVARCHAR(10) NOT NULL,
                        device_id UNIQUEIDENTIFIER NULL,
                        created_at DATETIME2(3) NOT NULL CONSTRAINT DF_active_login_sessions_created_at DEFAULT SYSUTCDATETIME(),
                        last_seen_at DATETIME2(3) NOT NULL CONSTRAINT DF_active_login_sessions_last_seen_at DEFAULT SYSUTCDATETIME(),
                        expires_at DATETIME2(3) NOT NULL,
                        CONSTRAINT PK_active_login_sessions PRIMARY KEY (user_id),
                        CONSTRAINT UQ_active_login_sessions_session_key UNIQUE (session_key),
                        CONSTRAINT CK_active_login_sessions_channel CHECK (channel IN (N'WEB', N'MOBILE')),
                        CONSTRAINT FK_active_login_sessions_user FOREIGN KEY (user_id) REFERENCES core.users(id) ON DELETE CASCADE
                    );
                    CREATE INDEX IX_active_login_sessions_expires_at
                        ON core.active_login_sessions(expires_at);
                END;

                IF COL_LENGTH(N'core.active_login_sessions', N'device_id') IS NULL
                    ALTER TABLE core.active_login_sessions ADD device_id UNIQUEIDENTIFIER NULL;
                """);

        // Embedded Tomcat không phục hồi HttpSession sau khi Spring Boot restart,
        // nên mọi khóa WEB cũ lúc khởi động đều là khóa mồ côi.
        try {
            jdbcTemplate.update("DELETE FROM core.active_login_sessions WHERE channel=N'WEB'");
            cleanupExpiredSessions();
        } catch (DataAccessException ex) {
            log.warn("Không thể dọn phiên đăng nhập lúc khởi động: {}", ex.getMessage());
        }
    }

    @Transactional(timeout = 5)
    public void claimWeb(long userId, String httpSessionId, UUID deviceId) {
        claim(userId, httpSessionId, CHANNEL_WEB, deviceId, WEB_LEASE_SECONDS);
    }

    /** Tương thích code cũ; phiên vẫn hoạt động nhưng không có same-device takeover. */
    @Transactional(timeout = 5)
    public void claimWeb(long userId, String httpSessionId) {
        claimWeb(userId, httpSessionId, null);
    }

    @Transactional(timeout = 5)
    public void claimMobile(long userId, UUID mobileSessionId, UUID deviceId) {
        if (mobileSessionId == null) {
            throw new IllegalArgumentException("Thiếu mã phiên mobile.");
        }
        claim(userId, mobileSessionId.toString(), CHANNEL_MOBILE, deviceId, MOBILE_LEASE_SECONDS);
    }

    private void claim(long userId,
                       String sessionKey,
                       String channel,
                       UUID deviceId,
                       int leaseSeconds) {
        if (sessionKey == null || sessionKey.isBlank()) {
            throw new IllegalArgumentException("Thiếu mã phiên đăng nhập.");
        }

        lockUser(userId);
        purgeExpiredLocked(userId);

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT TOP 1 channel, session_key, device_id " +
                        "FROM core.active_login_sessions WITH (UPDLOCK, HOLDLOCK) WHERE user_id=?",
                userId
        );
        if (!rows.isEmpty()) {
            String activeChannel = String.valueOf(rows.get(0).get("channel"));
            String activeSessionKey = String.valueOf(rows.get(0).get("session_key"));
            UUID activeDeviceId = asUuid(rows.get(0).get("device_id"));

            // Một request logout có thể đã thu hồi refresh token nhưng bị ngắt trước
            // khi xóa active_login_sessions. Khóa mobile kiểu này là khóa mồ côi và
            // không được phép chặn lần đăng nhập kế tiếp.
            boolean staleMobileLease = CHANNEL_MOBILE.equalsIgnoreCase(activeChannel)
                    && !isMobileRefreshSessionActive(activeSessionKey);
            if (staleMobileLease) {
                jdbcTemplate.update(
                        "DELETE FROM core.active_login_sessions WHERE user_id=? AND session_key=?",
                        userId,
                        activeSessionKey
                );
            } else {
                if (channel.equalsIgnoreCase(activeChannel) && sessionKey.equals(activeSessionKey)) {
                    touchLocked(userId, sessionKey, leaseSeconds);
                    return;
                }

                boolean samePhysicalDevice = channel.equalsIgnoreCase(activeChannel)
                        && deviceId != null
                        && deviceId.equals(activeDeviceId);
                if (!samePhysicalDevice) {
                    throw new ActiveLoginExistsException(activeChannel);
                }

                // Mở lại đúng trình duyệt/điện thoại: phiên tiến trình cũ không còn giá trị.
                if (CHANNEL_MOBILE.equalsIgnoreCase(activeChannel)) {
                    revokeMobileRefreshSession(activeSessionKey);
                }
                jdbcTemplate.update(
                        "DELETE FROM core.active_login_sessions WHERE user_id=? AND session_key=?",
                        userId,
                        activeSessionKey
                );
            }
        }

        jdbcTemplate.update(
                "INSERT INTO core.active_login_sessions " +
                        "(user_id, session_key, channel, device_id, created_at, last_seen_at, expires_at) " +
                        "VALUES (?, ?, ?, ?, SYSUTCDATETIME(), SYSUTCDATETIME(), DATEADD(SECOND, ?, SYSUTCDATETIME()))",
                userId,
                sessionKey,
                channel,
                deviceId,
                leaseSeconds
        );
    }

    @Transactional(timeout = 5)
    public boolean touchWeb(long userId, String httpSessionId) {
        if (httpSessionId == null || httpSessionId.isBlank()) {
            return false;
        }
        return jdbcTemplate.update(
                "UPDATE core.active_login_sessions SET last_seen_at=SYSUTCDATETIME(), " +
                        "expires_at=DATEADD(SECOND, ?, SYSUTCDATETIME()) " +
                        "WHERE user_id=? AND session_key=? AND channel=N'WEB'",
                WEB_LEASE_SECONDS,
                userId,
                httpSessionId
        ) > 0;
    }

    @Transactional(timeout = 5)
    public boolean touchMobile(long userId, UUID mobileSessionId, UUID deviceId) {
        if (mobileSessionId == null) {
            return false;
        }
        return jdbcTemplate.update(
                "UPDATE core.active_login_sessions SET last_seen_at=SYSUTCDATETIME(), " +
                        "expires_at=DATEADD(SECOND, ?, SYSUTCDATETIME()) " +
                        "WHERE user_id=? AND session_key=? AND channel=N'MOBILE' " +
                        "AND (device_id IS NULL OR device_id=?)",
                MOBILE_LEASE_SECONDS,
                userId,
                mobileSessionId.toString(),
                deviceId
        ) > 0;
    }

    /**
     * Re-acquire an expired mobile lease only when no other device currently owns
     * the account. This keeps Home/lock-screen transitions usable while still
     * releasing a killed app quickly enough for another device to sign in.
     */
    @Transactional(timeout = 5)
    public boolean touchOrReclaimMobile(long userId, UUID mobileSessionId, UUID deviceId) {
        if (mobileSessionId == null) {
            return false;
        }
        if (touchMobile(userId, mobileSessionId, deviceId)) {
            return true;
        }

        lockUser(userId);
        purgeExpiredLocked(userId);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT TOP 1 session_key, channel, device_id " +
                        "FROM core.active_login_sessions WITH (UPDLOCK, HOLDLOCK) WHERE user_id=?",
                userId
        );
        if (!rows.isEmpty()) {
            String activeKey = String.valueOf(rows.get(0).get("session_key"));
            String activeChannel = String.valueOf(rows.get(0).get("channel"));
            UUID activeDevice = asUuid(rows.get(0).get("device_id"));
            if (CHANNEL_MOBILE.equalsIgnoreCase(activeChannel)
                    && mobileSessionId.toString().equals(activeKey)
                    && (activeDevice == null || deviceId == null || activeDevice.equals(deviceId))) {
                touchLocked(userId, activeKey, MOBILE_LEASE_SECONDS);
                return true;
            }
            return false;
        }

        jdbcTemplate.update(
                "INSERT INTO core.active_login_sessions " +
                        "(user_id, session_key, channel, device_id, created_at, last_seen_at, expires_at) " +
                        "VALUES (?, ?, N'MOBILE', ?, SYSUTCDATETIME(), SYSUTCDATETIME(), " +
                        "DATEADD(SECOND, ?, SYSUTCDATETIME()))",
                userId,
                mobileSessionId.toString(),
                deviceId,
                MOBILE_LEASE_SECONDS
        );
        return true;
    }

    /**
     * Page close is best-effort: browsers also emit pagehide for reload and internal
     * navigation, therefore we shorten the lease instead of deleting immediately.
     * The next page's resume heartbeat has a newer epoch and expands the lease again.
     */
    @Transactional(timeout = 5)
    public void markWebClosing(Long userId, String httpSessionId) {
        if (userId == null || httpSessionId == null || httpSessionId.isBlank()) {
            return;
        }
        jdbcTemplate.update(
                "UPDATE core.active_login_sessions " +
                        "SET expires_at=CASE WHEN expires_at>DATEADD(SECOND, ?, SYSUTCDATETIME()) " +
                        "THEN DATEADD(SECOND, ?, SYSUTCDATETIME()) ELSE expires_at END " +
                        "WHERE user_id=? AND session_key=? AND channel=N'WEB'",
                WEB_LEASE_SECONDS,
                WEB_LEASE_SECONDS,
                userId,
                httpSessionId
        );
    }

    /**
     * Giữ phiên web trong lúc người dùng đang thanh toán ở cổng ngoài.
     * Không dùng heartbeat vì trang Casino không còn chạy khi điều hướng cùng tab sang VNPAY.
     */
    @Transactional(timeout = 5)
    public void extendWebForExternalPayment(Long userId, String httpSessionId, int seconds) {
        if (userId == null || httpSessionId == null || httpSessionId.isBlank()) {
            return;
        }
        int safeSeconds = Math.max(60, Math.min(seconds, 30 * 60));
        jdbcTemplate.update(
                "UPDATE core.active_login_sessions " +
                        "SET last_seen_at=SYSUTCDATETIME(), expires_at=DATEADD(SECOND, ?, SYSUTCDATETIME()) " +
                        "WHERE user_id=? AND session_key=? AND channel=N'WEB'",
                safeSeconds, userId, httpSessionId
        );
    }

    @Transactional(timeout = 5)
    public void releaseWebForUser(Long userId) {
        if (userId != null) {
            jdbcTemplate.update("DELETE FROM core.active_login_sessions WHERE user_id=? AND channel=N'WEB'", userId);
        }
    }

    @Transactional(timeout = 5)
    public void releaseWeb(Long userId, String httpSessionId) {
        if (userId != null && httpSessionId != null) {
            jdbcTemplate.update(
                    "DELETE FROM core.active_login_sessions WHERE user_id=? AND session_key=? AND channel=N'WEB'",
                    userId,
                    httpSessionId
            );
        }
    }

    @Transactional(timeout = 5)
    public void releaseMobile(Long userId, UUID mobileSessionId) {
        if (userId != null && mobileSessionId != null) {
            jdbcTemplate.update(
                    "DELETE FROM core.active_login_sessions WHERE user_id=? AND session_key=? AND channel=N'MOBILE'",
                    userId,
                    mobileSessionId.toString()
            );
        }
    }

    @Transactional(timeout = 5)
    public void releaseAnyBySessionKey(String sessionKey) {
        if (sessionKey != null && !sessionKey.isBlank()) {
            jdbcTemplate.update("DELETE FROM core.active_login_sessions WHERE session_key=?", sessionKey);
        }
    }

    @Scheduled(fixedDelay = 15_000L, initialDelay = 15_000L)
    public void cleanupExpiredSessions() {
        try {
            // Lease expiry only releases the single-device lock. It must not revoke
            // the refresh token because an app returning from the background may
            // legitimately reclaim the lease on the same physical device.
            jdbcTemplate.update(
                    "DELETE FROM core.active_login_sessions WHERE expires_at<=SYSUTCDATETIME()"
            );
        } catch (DataAccessException ex) {
            // Cleanup là best-effort; tuyệt đối không làm scheduler spam stack trace và
            // cạnh tranh connection với game realtime khi DB đang bận.
            log.debug("Bỏ qua lượt dọn active_login_sessions: {}", ex.getMessage());
        }
    }

    private void touchLocked(long userId, String sessionKey, int leaseSeconds) {
        jdbcTemplate.update(
                "UPDATE core.active_login_sessions SET last_seen_at=SYSUTCDATETIME(), " +
                        "expires_at=DATEADD(SECOND, ?, SYSUTCDATETIME()) WHERE user_id=? AND session_key=?",
                leaseSeconds,
                userId,
                sessionKey
        );
    }

    private void lockUser(long userId) {
        Long found = jdbcTemplate.queryForObject(
                "SELECT id FROM core.users WITH (UPDLOCK, HOLDLOCK) WHERE id=?",
                Long.class,
                userId
        );
        if (found == null) {
            throw new IllegalArgumentException("Không tìm thấy tài khoản.");
        }
    }

    private void purgeExpiredLocked(long userId) {
        // Expired rows are leases, not refresh-token revocations. Explicit logout
        // or same-device replacement still revokes the old mobile refresh token.
        jdbcTemplate.update(
                "DELETE FROM core.active_login_sessions WHERE user_id=? AND expires_at<=SYSUTCDATETIME()",
                userId
        );
    }

    private UUID asUuid(Object raw) {
        if (raw instanceof UUID value) return value;
        if (raw == null) return null;
        try {
            return UUID.fromString(String.valueOf(raw));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private boolean isMobileRefreshSessionActive(String sessionKey) {
        if (sessionKey == null || sessionKey.isBlank()) {
            return false;
        }
        try {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(1) FROM core.refresh_tokens " +
                            "WHERE id=? AND revoked_at IS NULL AND expires_at>SYSUTCDATETIME()",
                    Integer.class,
                    UUID.fromString(sessionKey)
            );
            return count != null && count > 0;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private void revokeMobileRefreshSession(String sessionKey) {
        if (sessionKey == null || sessionKey.isBlank()) return;
        try {
            jdbcTemplate.update(
                    "UPDATE core.refresh_tokens SET revoked_at=COALESCE(revoked_at, SYSUTCDATETIME()) WHERE id=?",
                    UUID.fromString(sessionKey)
            );
        } catch (IllegalArgumentException ignored) {
            // Dữ liệu cũ không phải UUID vẫn được xóa khỏi active_login_sessions.
        }
    }
}