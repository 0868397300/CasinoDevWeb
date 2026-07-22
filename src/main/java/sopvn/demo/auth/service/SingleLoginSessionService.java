package sopvn.demo.auth.service;

import jakarta.annotation.PostConstruct;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.auth.exception.ActiveLoginExistsException;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Một tài khoản chỉ được có đúng một phiên người chơi đang hoạt động tại một thời điểm.
 * Website và Flutter cùng dùng bảng này nên phía đăng nhập sau luôn bị từ chối.
 */
@Service
public class SingleLoginSessionService {

    public static final String CHANNEL_WEB = "WEB";
    public static final String CHANNEL_MOBILE = "MOBILE";

    private static final int WEB_LEASE_SECONDS = 45;
    private static final int MOBILE_LEASE_SECONDS = 30;
    private static final int WEB_CLOSING_GRACE_SECONDS = 3;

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
                END
                """);
    }

    @Transactional
    public void claimWeb(long userId, String httpSessionId) {
        claim(userId, httpSessionId, CHANNEL_WEB, null, WEB_LEASE_SECONDS);
    }

    @Transactional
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
                       long leaseSeconds) {
        if (sessionKey == null || sessionKey.isBlank()) {
            throw new IllegalArgumentException("Thiếu mã phiên đăng nhập.");
        }

        lockUser(userId);
        purgeExpiredLocked(userId);

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT TOP 1 channel, session_key, device_id FROM core.active_login_sessions WITH (UPDLOCK, HOLDLOCK) WHERE user_id=?",
                userId
        );
        if (!rows.isEmpty()) {
            String activeChannel = String.valueOf(rows.get(0).get("channel"));
            String activeSessionKey = String.valueOf(rows.get(0).get("session_key"));
            if (channel.equalsIgnoreCase(activeChannel) && sessionKey.equals(activeSessionKey)) {
                jdbcTemplate.update(
                        "UPDATE core.active_login_sessions SET last_seen_at=SYSUTCDATETIME(), " +
                                "expires_at=DATEADD(SECOND, ?, SYSUTCDATETIME()) WHERE user_id=? AND session_key=?",
                        leaseSeconds,
                        userId,
                        sessionKey
                );
                return;
            }

            // Mobile tokens are intentionally memory-only. When the same physical
            // device opens the app again, replace its previous process session
            // immediately instead of forcing the user to wait for the short lease.
            UUID activeDeviceId = asUuid(rows.get(0).get("device_id"));
            if (CHANNEL_MOBILE.equalsIgnoreCase(channel)
                    && CHANNEL_MOBILE.equalsIgnoreCase(activeChannel)
                    && deviceId != null
                    && deviceId.equals(activeDeviceId)) {
                revokeMobileRefreshSession(activeSessionKey);
                jdbcTemplate.update(
                        "DELETE FROM core.active_login_sessions WHERE user_id=? AND session_key=? AND channel=N'MOBILE'",
                        userId,
                        activeSessionKey
                );
            } else {
                throw new ActiveLoginExistsException(activeChannel);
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

    @Transactional
    public boolean touchWeb(long userId, String httpSessionId) {
        if (httpSessionId == null || httpSessionId.isBlank()) {
            return false;
        }
        int updated = jdbcTemplate.update(
                "UPDATE core.active_login_sessions SET last_seen_at=SYSUTCDATETIME(), " +
                        "expires_at=DATEADD(SECOND, ?, SYSUTCDATETIME()) " +
                        "WHERE user_id=? AND session_key=? AND channel=N'WEB' AND expires_at>SYSUTCDATETIME()",
                WEB_LEASE_SECONDS,
                userId,
                httpSessionId
        );
        return updated > 0;
    }

    @Transactional
    public boolean touchMobile(long userId, UUID mobileSessionId, UUID deviceId) {
        if (mobileSessionId == null) {
            return false;
        }
        int updated = jdbcTemplate.update(
                "UPDATE core.active_login_sessions SET last_seen_at=SYSUTCDATETIME(), " +
                        "expires_at=DATEADD(SECOND, ?, SYSUTCDATETIME()) " +
                        "WHERE user_id=? AND session_key=? AND channel=N'MOBILE' " +
                        "AND (device_id IS NULL OR device_id=?) AND expires_at>SYSUTCDATETIME()",
                MOBILE_LEASE_SECONDS,
                userId,
                mobileSessionId.toString(),
                deviceId
        );
        return updated > 0;
    }

    @Transactional
    public void markWebClosing(Long userId, String httpSessionId) {
        if (userId == null || httpSessionId == null || httpSessionId.isBlank()) {
            return;
        }
        jdbcTemplate.update(
                "UPDATE core.active_login_sessions SET expires_at=DATEADD(SECOND, ?, SYSUTCDATETIME()) " +
                        "WHERE user_id=? AND session_key=? AND channel=N'WEB'",
                WEB_CLOSING_GRACE_SECONDS,
                userId,
                httpSessionId
        );
    }

    @Transactional
    public void releaseWebForUser(Long userId) {
        if (userId == null) {
            return;
        }
        jdbcTemplate.update(
                "DELETE FROM core.active_login_sessions WHERE user_id=? AND channel=N'WEB'",
                userId
        );
    }

    @Transactional
    public void releaseWeb(Long userId, String httpSessionId) {
        if (userId == null || httpSessionId == null) {
            return;
        }
        jdbcTemplate.update(
                "DELETE FROM core.active_login_sessions WHERE user_id=? AND session_key=? AND channel=N'WEB'",
                userId,
                httpSessionId
        );
    }

    @Transactional
    public void releaseMobile(Long userId, UUID mobileSessionId) {
        if (userId == null || mobileSessionId == null) {
            return;
        }
        jdbcTemplate.update(
                "DELETE FROM core.active_login_sessions WHERE user_id=? AND session_key=? AND channel=N'MOBILE'",
                userId,
                mobileSessionId.toString()
        );
    }

    @Transactional
    public void releaseAnyBySessionKey(String sessionKey) {
        if (sessionKey == null || sessionKey.isBlank()) {
            return;
        }
        jdbcTemplate.update("DELETE FROM core.active_login_sessions WHERE session_key=?", sessionKey);
    }

    private UUID asUuid(Object raw) {
        if (raw instanceof UUID value) {
            return value;
        }
        if (raw == null) {
            return null;
        }
        try {
            return UUID.fromString(String.valueOf(raw));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private void revokeMobileRefreshSession(String sessionKey) {
        if (sessionKey == null || sessionKey.isBlank()) {
            return;
        }
        try {
            jdbcTemplate.update(
                    "UPDATE core.refresh_tokens SET revoked_at=COALESCE(revoked_at, SYSUTCDATETIME()) WHERE id=?",
                    UUID.fromString(sessionKey)
            );
        } catch (IllegalArgumentException ignored) {
            // Phiên dữ liệu cũ không phải UUID vẫn được xóa khỏi bảng active phía trên.
        }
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
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT session_key, channel, expires_at FROM core.active_login_sessions WITH (UPDLOCK, HOLDLOCK) WHERE user_id=?",
                userId
        );
        if (rows.isEmpty()) {
            return;
        }

        Object expiresRaw = rows.get(0).get("expires_at");
        LocalDateTime expiresAt = expiresRaw instanceof Timestamp timestamp
                ? timestamp.toLocalDateTime()
                : expiresRaw instanceof LocalDateTime value ? value : null;
        if (expiresAt != null && expiresAt.isAfter(LocalDateTime.now(ZoneOffset.UTC))) {
            return;
        }

        String sessionKey = String.valueOf(rows.get(0).get("session_key"));
        String channel = String.valueOf(rows.get(0).get("channel"));
        if (CHANNEL_MOBILE.equalsIgnoreCase(channel)) {
            try {
                UUID sessionId = UUID.fromString(sessionKey);
                jdbcTemplate.update(
                        "UPDATE core.refresh_tokens SET revoked_at=COALESCE(revoked_at, SYSUTCDATETIME()) WHERE id=?",
                        sessionId
                );
            } catch (IllegalArgumentException ignored) {
                // Dữ liệu phiên cũ không đúng UUID vẫn được xóa phía dưới.
            }
        }
        jdbcTemplate.update("DELETE FROM core.active_login_sessions WHERE user_id=?", userId);
    }
}
