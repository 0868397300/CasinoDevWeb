package sopvn.demo.game.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * Kích hoạt cấu hình đang chờ đúng tại biên tạo ván mới.
 *
 * Không gọi service này trong lúc nhận cược, chia bài hoặc trả thưởng. Mỗi engine
 * chỉ gọi một lần ngay trước khi tạo ván/session mới, sau đó giữ snapshot cấu hình
 * cho đến khi ván kết thúc.
 */
@Service
public class GameConfigActivationService {

    private final JdbcTemplate jdbc;

    public GameConfigActivationService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public void activateDueForNextRound(String gameCode, String roomCode) {
        if (gameCode == null || gameCode.isBlank()) {
            return;
        }

        List<Long> gameIds = jdbc.query(
                "SELECT TOP 1 id FROM game.games WHERE code=?",
                (rs, rowNum) -> rs.getLong(1),
                gameCode.trim());
        if (gameIds.isEmpty()) return;
        Long gameId = gameIds.get(0);

        // Cấu hình toàn game được kích hoạt trước. Những phòng đang chạy vẫn giữ
        // snapshot cũ; mỗi phòng chỉ đọc bản mới khi tự mở ván kế tiếp.
        activateScope(gameId, null);

        if (roomCode == null || roomCode.isBlank()) {
            return;
        }
        List<Long> roomIds = jdbc.query(
                "SELECT id FROM game.game_rooms WHERE game_id=? AND room_code=?",
                (rs, rowNum) -> rs.getLong(1),
                gameId,
                roomCode.trim());
        if (!roomIds.isEmpty()) {
            activateScope(gameId, roomIds.get(0));
        }
    }

    private void activateScope(Long gameId, Long roomId) {
        String selectScopePredicate = roomId == null ? "b.room_id IS NULL" : "b.room_id=?";
        String updateScopePredicate = roomId == null ? "room_id IS NULL" : "room_id=?";
        Object[] args = roomId == null ? new Object[]{gameId} : new Object[]{gameId, roomId};

        String pendingSql = """
                SELECT TOP (1) b.id, b.ruleset_id, b.odds_profile_id,
                       rs.is_active AS ruleset_active, op.is_active AS odds_active,
                       rs.game_id AS ruleset_game_id, g.code AS game_code,
                       JSON_VALUE(op.params_json,'$.gameCode') AS odds_game_code
                FROM game.game_rule_bindings b WITH (UPDLOCK, HOLDLOCK)
                JOIN game.games g ON g.id=b.game_id
                LEFT JOIN game.game_rule_sets rs ON rs.id=b.ruleset_id
                LEFT JOIN game.odds_profiles op ON op.id=b.odds_profile_id
                WHERE b.game_id=?
                  AND %s
                  AND b.status=N'SCHEDULED'
                  AND (b.effective_from IS NULL OR b.effective_from<=SYSUTCDATETIME())
                ORDER BY ISNULL(b.effective_from, b.created_at), b.id
                """.formatted(selectScopePredicate);

        List<Map<String, Object>> pending = jdbc.queryForList(pendingSql, args);
        if (pending.isEmpty()) {
            return;
        }

        Map<String, Object> pendingRow = pending.get(0);
        Long pendingId = ((Number) pendingRow.get("id")).longValue();
        boolean sameRuleGame = pendingRow.get("ruleset_game_id") instanceof Number n
                && n.longValue() == gameId.longValue();
        String expectedGameCode = String.valueOf(pendingRow.get("game_code"));
        String oddsGameCode = pendingRow.get("odds_game_code") == null
                ? null : String.valueOf(pendingRow.get("odds_game_code"));
        boolean sameOddsGame = oddsGameCode != null && oddsGameCode.equalsIgnoreCase(expectedGameCode);
        if (!isTrue(pendingRow.get("ruleset_active"))
                || !isTrue(pendingRow.get("odds_active"))
                || !sameRuleGame
                || !sameOddsGame) {
            jdbc.update("""
                    UPDATE game.game_rule_bindings
                    SET status=N'CANCELLED', cancelled_at=SYSUTCDATETIME(),
                        reason=CONCAT(ISNULL(reason,N''), N' | Tự hủy: luật/tỷ lệ đã tắt hoặc không thuộc đúng game'),
                        row_version=row_version+1
                    WHERE id=? AND status=N'SCHEDULED'
                    """, pendingId);
            return;
        }

        String supersedeSql = """
                UPDATE game.game_rule_bindings
                SET status=N'SUPERSEDED', superseded_at=SYSUTCDATETIME(), row_version=row_version+1
                WHERE game_id=?
                  AND %s
                  AND status=N'ACTIVE'
                  AND id<>?
                """.formatted(updateScopePredicate);

        jdbc.update(supersedeSql, append(args, pendingId));

        jdbc.update("""
                UPDATE game.game_rule_bindings
                SET status=N'ACTIVE', activated_at=SYSUTCDATETIME(), row_version=row_version+1
                WHERE id=? AND status=N'SCHEDULED'
                """, pendingId);

        try {
            jdbc.update("""
                    INSERT INTO admin.admin_actions(action_type, target_type, target_id, reason, created_at)
                    VALUES(N'GAME_CONFIG_ACTIVATED', N'game.game_rule_bindings', ?,
                           N'Tự động kích hoạt tại biên tạo ván mới', SYSUTCDATETIME())
                    """, pendingId);
        } catch (Exception ignored) {
            // Bảng audit là bổ trợ; không được làm hỏng luồng mở ván.
        }
    }

    private boolean isTrue(Object value) {
        if (value instanceof Boolean b) return b;
        if (value instanceof Number n) return n.intValue() != 0;
        return value != null && Boolean.parseBoolean(String.valueOf(value));
    }

    private Object[] append(Object[] source, Object value) {
        Object[] out = new Object[source.length + 1];
        System.arraycopy(source, 0, out, 0, source.length);
        out[source.length] = value;
        return out;
    }
}
