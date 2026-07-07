package sopvn.demo.game.service;

import jakarta.annotation.PostConstruct;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
public class GameRoomPresenceService {

    private static final int STALE_SECONDS = 120;

    private final JdbcTemplate jdbcTemplate;

    public GameRoomPresenceService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public record RoomPresenceRow(
            Long id,
            Long gameId,
            String gameCode,
            String gameName,
            Long roomId,
            String roomCode,
            String roomName,
            Long userId,
            String username,
            String email,
            LocalDateTime joinedAt,
            LocalDateTime lastSeenAt
    ) {}

    @PostConstruct
    public void ensureSchema() {
        try {
            Integer tableExists = jdbcTemplate.queryForObject(
                    "SELECT CASE WHEN OBJECT_ID(N'game.room_members', N'U') IS NULL THEN 0 ELSE 1 END",
                    Integer.class
            );
            if (tableExists == null || tableExists == 0) {
                jdbcTemplate.execute("""
                        CREATE TABLE game.room_members (
                            id BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT PK_room_members PRIMARY KEY,
                            room_id BIGINT NOT NULL,
                            user_id BIGINT NOT NULL,
                            seat_no INT NULL,
                            joined_at DATETIME2(3) NOT NULL CONSTRAINT DF_room_members_joined DEFAULT SYSUTCDATETIME(),
                            left_at DATETIME2(3) NULL,
                            last_seen_at DATETIME2(3) NOT NULL CONSTRAINT DF_room_members_last_seen DEFAULT SYSUTCDATETIME()
                        )
                        """);
            }

            Integer hasLastSeen = jdbcTemplate.queryForObject(
                    "SELECT CASE WHEN COL_LENGTH('game.room_members', 'last_seen_at') IS NULL THEN 0 ELSE 1 END",
                    Integer.class
            );
            if (hasLastSeen == null || hasLastSeen == 0) {
                jdbcTemplate.execute("ALTER TABLE game.room_members ADD last_seen_at DATETIME2(3) NULL");
                jdbcTemplate.update("UPDATE game.room_members SET last_seen_at = COALESCE(left_at, joined_at, SYSUTCDATETIME()) WHERE last_seen_at IS NULL");
                jdbcTemplate.execute("ALTER TABLE game.room_members ALTER COLUMN last_seen_at DATETIME2(3) NOT NULL");
            }

            // Nếu DB cũ từng bị ghi trùng active record, dọn bớt trước khi tạo unique index.
            jdbcTemplate.update("""
                    WITH duplicated AS (
                        SELECT id,
                               ROW_NUMBER() OVER (PARTITION BY room_id, user_id ORDER BY last_seen_at DESC, id DESC) AS rn
                        FROM game.room_members
                        WHERE left_at IS NULL
                    )
                    DELETE FROM duplicated WHERE rn > 1
                    """);

            createIndexIfMissing("IX_room_members_active_room", "CREATE INDEX IX_room_members_active_room ON game.room_members(room_id, left_at, last_seen_at) INCLUDE(user_id, joined_at)");
            createIndexIfMissing("IX_room_members_active_user", "CREATE INDEX IX_room_members_active_user ON game.room_members(user_id, left_at, last_seen_at) INCLUDE(room_id, joined_at)");
            createIndexIfMissing("UX_room_members_active_user_room", "CREATE UNIQUE INDEX UX_room_members_active_user_room ON game.room_members(room_id, user_id) WHERE left_at IS NULL");
        } catch (Exception ex) {
            // Không chặn app khởi động. Nếu DB không cho ALTER, chạy patch SQL trong thư mục resources/db.
            ex.printStackTrace();
        }
    }

    private void createIndexIfMissing(String indexName, String ddl) {
        Integer exists = jdbcTemplate.queryForObject(
                "SELECT COUNT(1) FROM sys.indexes WHERE name = ? AND object_id = OBJECT_ID(N'game.room_members')",
                Integer.class,
                indexName
        );
        if (exists == null || exists == 0) {
            jdbcTemplate.execute(ddl);
        }
    }

    @Transactional
    public void joinRoom(String gameCode, String roomCode, Long userId) {
        if (userId == null) return;
        String g = normalize(gameCode);
        String r = normalize(roomCode);
        if (g.isBlank() || r.isBlank()) return;

        Long roomId = findActiveRoomId(g, r);
        if (roomId == null) return;

        // Một user tại một thời điểm chỉ được tính đang đứng ở một phòng.
        // Khi chuyển phòng/game, xóa record active cũ để admin không thấy user bị kẹt ở nhiều phòng.
        jdbcTemplate.update("DELETE FROM game.room_members WHERE user_id = ? AND left_at IS NULL AND room_id <> ?", userId, roomId);

        int updated = jdbcTemplate.update(
                "UPDATE game.room_members " +
                        "SET last_seen_at = SYSUTCDATETIME(), left_at = NULL " +
                        "WHERE room_id = ? AND user_id = ? AND left_at IS NULL",
                roomId,
                userId
        );

        if (updated == 0) {
            jdbcTemplate.update(
                    "INSERT INTO game.room_members(room_id, user_id, seat_no, joined_at, left_at, last_seen_at) " +
                            "VALUES(?, ?, NULL, SYSUTCDATETIME(), NULL, SYSUTCDATETIME())",
                    roomId,
                    userId
            );
        }
    }

    @Transactional
    public void heartbeat(String gameCode, String roomCode, Long userId) {
        if (userId == null) return;
        String g = normalize(gameCode);
        String r = normalize(roomCode);
        if (g.isBlank() || r.isBlank()) return;

        Long roomId = findActiveRoomId(g, r);
        if (roomId == null) return;

        int updated = jdbcTemplate.update(
                "UPDATE game.room_members SET last_seen_at = SYSUTCDATETIME() " +
                        "WHERE room_id = ? AND user_id = ? AND left_at IS NULL",
                roomId,
                userId
        );
        if (updated == 0) {
            joinRoom(g, r, userId);
        }
    }

    @Transactional
    public void leaveRoom(String gameCode, String roomCode, Long userId) {
        if (userId == null) return;
        String g = normalize(gameCode);
        String r = normalize(roomCode);
        if (g.isBlank() || r.isBlank()) return;

        Long roomId = findRoomId(g, r);
        if (roomId == null) return;

        jdbcTemplate.update("DELETE FROM game.room_members WHERE room_id = ? AND user_id = ? AND left_at IS NULL", roomId, userId);
    }

    @Transactional
    public void leaveAllRooms(Long userId) {
        if (userId == null) return;
        jdbcTemplate.update("DELETE FROM game.room_members WHERE user_id = ? AND left_at IS NULL", userId);
    }

    @Scheduled(fixedDelay = 60_000L, initialDelay = 60_000L)
    @Transactional
    public void cleanupStaleActiveRooms() {
        jdbcTemplate.update(
                "DELETE FROM game.room_members " +
                        "WHERE left_at IS NOT NULL " +
                        "OR (left_at IS NULL AND last_seen_at < DATEADD(SECOND, ?, SYSUTCDATETIME()))",
                -STALE_SECONDS
        );
    }

    @Transactional(readOnly = true)
    public long countActiveByRoom(long roomId) {
        Number n = jdbcTemplate.queryForObject(
                "SELECT COUNT(1) FROM game.room_members WHERE room_id = ? AND left_at IS NULL",
                Number.class,
                roomId
        );
        return n == null ? 0L : n.longValue();
    }

    @Transactional(readOnly = true)
    public List<RoomPresenceRow> listActiveMembers(Long gameId, Long roomId) {
        StringBuilder sql = new StringBuilder("""
                SELECT rm.id,
                       g.id AS game_id, g.code AS game_code, g.name AS game_name,
                       r.id AS room_id, r.room_code, r.name AS room_name,
                       u.id AS user_id, u.username, u.email,
                       rm.joined_at, rm.last_seen_at
                FROM game.room_members rm
                JOIN game.game_rooms r ON r.id = rm.room_id
                JOIN game.games g ON g.id = r.game_id
                JOIN core.users u ON u.id = rm.user_id
                WHERE rm.left_at IS NULL
                """);

        if (gameId != null && roomId != null) {
            sql.append(" AND g.id = ? AND r.id = ? ");
            sql.append(" ORDER BY rm.last_seen_at DESC, rm.joined_at DESC ");
            return jdbcTemplate.query(sql.toString(), this::mapRow, gameId, roomId);
        }
        if (gameId != null) {
            sql.append(" AND g.id = ? ");
            sql.append(" ORDER BY r.room_code ASC, rm.last_seen_at DESC ");
            return jdbcTemplate.query(sql.toString(), this::mapRow, gameId);
        }
        if (roomId != null) {
            sql.append(" AND r.id = ? ");
            sql.append(" ORDER BY rm.last_seen_at DESC, rm.joined_at DESC ");
            return jdbcTemplate.query(sql.toString(), this::mapRow, roomId);
        }

        sql.append(" ORDER BY g.code ASC, r.room_code ASC, rm.last_seen_at DESC ");
        return jdbcTemplate.query(sql.toString(), this::mapRow);
    }

    private RoomPresenceRow mapRow(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new RoomPresenceRow(
                rs.getLong("id"),
                rs.getLong("game_id"),
                rs.getString("game_code"),
                rs.getString("game_name"),
                rs.getLong("room_id"),
                rs.getString("room_code"),
                rs.getString("room_name"),
                rs.getLong("user_id"),
                rs.getString("username"),
                rs.getString("email"),
                toLocalDateTime(rs.getTimestamp("joined_at")),
                toLocalDateTime(rs.getTimestamp("last_seen_at"))
        );
    }

    private Long findActiveRoomId(String gameCode, String roomCode) {
        List<Long> ids = jdbcTemplate.queryForList(
                "SELECT TOP 1 r.id " +
                        "FROM game.game_rooms r " +
                        "JOIN game.games g ON g.id = r.game_id " +
                        "WHERE UPPER(LTRIM(RTRIM(g.code))) = ? " +
                        "AND UPPER(LTRIM(RTRIM(r.room_code))) = ? " +
                        "AND UPPER(LTRIM(RTRIM(r.status))) = N'ACTIVE'",
                Long.class,
                gameCode,
                roomCode
        );
        return ids.isEmpty() ? null : ids.get(0);
    }

    private Long findRoomId(String gameCode, String roomCode) {
        List<Long> ids = jdbcTemplate.queryForList(
                "SELECT TOP 1 r.id " +
                        "FROM game.game_rooms r " +
                        "JOIN game.games g ON g.id = r.game_id " +
                        "WHERE UPPER(LTRIM(RTRIM(g.code))) = ? " +
                        "AND UPPER(LTRIM(RTRIM(r.room_code))) = ?",
                Long.class,
                gameCode,
                roomCode
        );
        return ids.isEmpty() ? null : ids.get(0);
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    private LocalDateTime toLocalDateTime(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }
}
