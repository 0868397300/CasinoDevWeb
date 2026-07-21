package sopvn.demo.client.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public class DeviceCenterRepository {

    @PersistenceContext
    private EntityManager em;

    public record DeviceRow(
            UUID id,
            String deviceFingerprint,
            String platform,
            LocalDateTime lastSeenAt,
            LocalDateTime createdAt,
            long refreshTokenCount,
            long activeTokenCount
    ) {}

    @Transactional
    public UUID touchDevice(long userId, String fingerprint, String platform) {
        String safePlatform = normalizePlatform(platform);

        em.createNativeQuery("""
                MERGE core.user_devices WITH (HOLDLOCK) AS target
                USING (
                    SELECT
                        CAST(? AS BIGINT) AS user_id,
                        CAST(? AS NVARCHAR(128)) AS device_fingerprint
                ) AS src
                ON target.user_id = src.user_id
                   AND target.device_fingerprint = src.device_fingerprint
                WHEN MATCHED THEN
                    UPDATE SET
                        platform = ?,
                        last_seen_at = SYSUTCDATETIME(),
                        status = COALESCE(NULLIF(LTRIM(RTRIM(status)), N''), N'ACTIVE')
                WHEN NOT MATCHED THEN
                    INSERT (user_id, device_fingerprint, platform, last_seen_at, created_at, status)
                    VALUES (src.user_id, src.device_fingerprint, ?, SYSUTCDATETIME(), SYSUTCDATETIME(), N'ACTIVE');
                """)
                .setParameter(1, userId)
                .setParameter(2, fingerprint)
                .setParameter(3, safePlatform)
                .setParameter(4, safePlatform)
                .executeUpdate();

        Object idObj = em.createNativeQuery("""
                SELECT TOP 1 id
                FROM core.user_devices
                WHERE user_id = ?
                  AND device_fingerprint = ?
                ORDER BY last_seen_at DESC
                """)
                .setParameter(1, userId)
                .setParameter(2, fingerprint)
                .getSingleResult();

        return toUuid(idObj);
    }

    @Transactional(readOnly = true)
    public List<DeviceRow> listByUser(long userId) {
        List<Object[]> rows = em.createNativeQuery("""
                SELECT
                    d.id,
                    d.device_fingerprint,
                    d.platform,
                    d.last_seen_at,
                    d.created_at,
                    COUNT(rt.id) AS refresh_token_count,
                    SUM(
                        CASE
                            WHEN rt.id IS NOT NULL
                             AND rt.revoked_at IS NULL
                             AND rt.expires_at > SYSUTCDATETIME()
                            THEN 1 ELSE 0
                        END
                    ) AS active_token_count
                FROM core.user_devices d
                LEFT JOIN core.refresh_tokens rt ON rt.device_id = d.id
                WHERE d.user_id = ?
                GROUP BY
                    d.id,
                    d.device_fingerprint,
                    d.platform,
                    d.last_seen_at,
                    d.created_at
                ORDER BY d.last_seen_at DESC
                """)
                .setParameter(1, userId)
                .getResultList();

        return rows.stream()
                .map(r -> new DeviceRow(
                        toUuid(r[0]),
                        str(r[1]),
                        str(r[2]),
                        toLocalDateTime(r[3]),
                        toLocalDateTime(r[4]),
                        toLong(r[5]),
                        toLong(r[6])
                ))
                .toList();
    }

    private String normalizePlatform(String platform) {
        if (platform == null || platform.isBlank()) return "WEB";
        String p = platform.trim().toUpperCase();
        if ("ANDROID".equals(p) || "IOS".equals(p) || "WEB".equals(p)) return p;
        return "WEB";
    }

    private UUID toUuid(Object value) {
        if (value == null) return null;
        if (value instanceof UUID uuid) return uuid;
        return UUID.fromString(String.valueOf(value));
    }

    private String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private long toLong(Object value) {
        if (value == null) return 0L;
        if (value instanceof Number n) return n.longValue();
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (Exception ex) {
            return 0L;
        }
    }

    private LocalDateTime toLocalDateTime(Object value) {
        if (value == null) return null;
        if (value instanceof LocalDateTime dt) return dt;
        return LocalDateTime.parse(String.valueOf(value).replace(" ", "T"));
    }
}