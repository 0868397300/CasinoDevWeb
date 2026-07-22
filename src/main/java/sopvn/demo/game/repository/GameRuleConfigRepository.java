package sopvn.demo.game.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.game.dto.GameRuleOddsConfig;

@Repository
public class GameRuleConfigRepository {

    @PersistenceContext
    private EntityManager em;

    @Transactional(readOnly = true)
    public GameRuleOddsConfig findForRoom(String gameCode, String roomCode) {
        if (gameCode == null || gameCode.isBlank()) {
            return null;
        }
        try {
            String sql = """
                    SELECT TOP (1)
                           b.id AS binding_id,
                           rs.id AS ruleset_id,
                           rs.version AS ruleset_version,
                           rs.config_json,
                           op.id AS odds_profile_id,
                           op.code AS odds_profile_code,
                           op.name AS odds_profile_name,
                           op.params_json
                    FROM game.games g
                    LEFT JOIN game.game_rooms r
                           ON r.game_id = g.id
                          AND r.room_code = :roomCode
                    JOIN game.game_rule_bindings b
                           ON b.game_id = g.id
                          AND (b.room_id = r.id OR b.room_id IS NULL)
                          AND ISNULL(b.status, N'ACTIVE') = N'ACTIVE'
                    JOIN game.game_rule_sets rs
                           ON rs.id = b.ruleset_id
                          AND ISNULL(rs.is_active, 0) = 1
                    LEFT JOIN game.odds_profiles op
                           ON op.id = b.odds_profile_id
                          AND ISNULL(op.is_active, 1) = 1
                    WHERE g.code = :gameCode
                    ORDER BY CASE WHEN b.room_id = r.id THEN 0 ELSE 1 END, b.id DESC
                    """;
            Object[] row = (Object[]) em.createNativeQuery(sql)
                    .setParameter("gameCode", gameCode)
                    .setParameter("roomCode", roomCode == null ? "" : roomCode)
                    .getSingleResult();
            return map(row);
        } catch (NoResultException ex) {
            // Không tự lấy luật mới nhất chỉ vì được bật. Game chỉ đổi cấu hình
            // thông qua binding ACTIVE để workflow lên lịch không bị vượt qua.
            return null;
        }
    }

    @Transactional(readOnly = true)
    public GameRuleOddsConfig findActiveRuleSetFallback(String gameCode) {
        try {
            Object[] row = (Object[]) em.createNativeQuery("""
                    SELECT TOP (1)
                           NULL AS binding_id,
                           rs.id AS ruleset_id,
                           rs.version AS ruleset_version,
                           rs.config_json,
                           NULL AS odds_profile_id,
                           NULL AS odds_profile_code,
                           NULL AS odds_profile_name,
                           NULL AS params_json
                    FROM game.game_rule_sets rs
                    JOIN game.games g ON g.id = rs.game_id
                    WHERE g.code = :gameCode AND ISNULL(rs.is_active, 0) = 1
                    ORDER BY rs.version DESC, rs.id DESC
                    """)
                    .setParameter("gameCode", gameCode)
                    .getSingleResult();
            return map(row);
        } catch (NoResultException ex) {
            return null;
        }
    }

    private GameRuleOddsConfig map(Object[] row) {
        if (row == null) return null;
        return new GameRuleOddsConfig(
                toLong(row[0]),
                toLong(row[1]),
                toInt(row[2]),
                row[3] == null ? null : row[3].toString(),
                toLong(row[4]),
                row[5] == null ? null : row[5].toString(),
                row[6] == null ? null : row[6].toString(),
                row[7] == null ? null : row[7].toString()
        );
    }

    private Long toLong(Object v) {
        return v == null ? null : ((Number) v).longValue();
    }

    private Integer toInt(Object v) {
        return v == null ? null : ((Number) v).intValue();
    }
}
