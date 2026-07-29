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
 * Shared login lock for the website and mobile app.
 *
 * This version intentionally does not rely on unload/pagehide because browsers
 * cannot reliably distinguish between closing a tab, reloading, navigating to
 * another page, and redirecting to VNPay. Sessions are maintained using a lease
 * and heartbeat. When reopened on the same device, the old session is replaced
 * immediately; other devices remain blocked until the lease expires.
 */
@Service
public class SingleLoginSessionService {

    private static final Logger log = LoggerFactory.getLogger(SingleLoginSessionService.class);

    public static final String CHANNEL_WEB = "WEB";
    public static final String CHANNEL_MOBILE = "MOBILE";

    /** The web heartbeat runs every 10 seconds; a short lease releases the lock when the browser is closed. */
    private static final int WEB_LEASE_SECONDS = 30;
    /** The mobile lease is short; the open app renews it through heartbeat, and a terminated app releases the lock quickly. */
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

        // Embedded Tomcat does not restore HttpSession after a Spring Boot restart,
        // so all old WEB locks at startup are orphaned locks.
        try {
            jdbcTemplate.update("DELETE FROM core.active_login_sessions WHERE channel=N'WEB'");
            cleanupExpiredSessions();
        } catch (DataAccessException ex) {
            log.warn("Unable to clean up login sessions at startup: {}", ex.getMessage());
        }
    }

    @Transactional(timeout = 5)
    public void claimWeb(long userId, String httpSessionId, UUID deviceId) {
        claim(userId, httpSessionId, CHANNEL_WEB, deviceId, WEB_LEASE_SECONDS);
    }

    /** Compatible with old code; the session still works but does not support same-device takeover. */
    @Transactional(timeout = 5)
    public void claimWeb(long userId, String httpSessionId) {
        claimWeb(userId, httpSessionId, null);
    }

    @Transactional(timeout = 5)
    public void claimMobile(long userId, UUID mobileSessionId, UUID deviceId) {
        if (mobileSessionId == null) {
            throw new IllegalArgumentException("Mobile session ID is required.");
        }
        claim(userId, mobileSessionId.toString(), CHANNEL_MOBILE, deviceId, MOBILE_LEASE_SECONDS);
    }

    private void claim(long userId,
                       String sessionKey,
                       String channel,
                       UUID deviceId,
                       int leaseSeconds) {
        if (sessionKey == null || sessionKey.isBlank()) {
            throw new IllegalArgumentException("Login session ID is required.");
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

            // A logout request may have revoked the refresh token but been interrupted
            // before deleting active_login_sessions. This type of mobile lock is orphaned
            // and must not block the next login attempt.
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

                // Reopening on the same browser or phone invalidates the old process session.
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
     * Keep the web session active while the user is paying through an external gateway.
     * Heartbeat is not used because the Casino page is no longer running when the same
     * browser tab is redirected to VNPAY.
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
            // Cleanup is best-effort; it must never cause the scheduler to spam stack traces
            // or compete for connections with realtime games while the database is busy.
            log.debug("Skipping active_login_sessions cleanup cycle: {}", ex.getMessage());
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
            throw new IllegalArgumentException("Account not found.");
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
            // Old non-UUID data is still removed from active_login_sessions.
        }
    }
}