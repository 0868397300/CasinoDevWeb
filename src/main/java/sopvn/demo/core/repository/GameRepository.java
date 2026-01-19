package sopvn.demo.core.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import sopvn.demo.core.dto.GameDetailDto;

@Repository
public class GameRepository {

    private final JdbcTemplate jdbc;

    public GameRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public GameDetailDto findActiveGameByCode(String code) {
        String sql = """
            SELECT TOP 1
                g.id, g.code, g.name, g.status,
                g.min_bet, g.max_bet,
                COALESCE(g.thumbnail_url, a.url) AS thumbnail_url
            FROM game.games g
            OUTER APPLY (
                SELECT TOP 1 url
                FROM game.game_assets
                WHERE game_id = g.id AND type = N'THUMBNAIL'
                ORDER BY sort_order ASC, id ASC
            ) a
            WHERE g.code = ? AND g.status = N'ACTIVE'
        """;
        return jdbc.query(sql, rs -> {
            if (!rs.next()) return null;
            GameDetailDto d = new GameDetailDto();
            d.setId(rs.getLong("id"));
            d.setCode(rs.getString("code"));
            d.setName(rs.getString("name"));
            d.setStatus(rs.getString("status"));
            d.setMinBet(rs.getLong("min_bet"));
            d.setMaxBet(rs.getLong("max_bet"));
            d.setThumbnailUrl(rs.getString("thumbnail_url"));
            return d;
        }, code);
    }

    public long nextRoundNoForGameNoRoom(long gameId) {
        // Serialize per-game round_no allocation using UPDLOCK+HOLDLOCK
        String sql = """
            SELECT ISNULL(MAX(round_no), 0) + 1
            FROM game.game_rounds WITH (UPDLOCK, HOLDLOCK)
            WHERE game_id = ? AND room_id IS NULL
        """;
        Long v = jdbc.queryForObject(sql, Long.class, gameId);
        return v == null ? 1L : v;
    }
}
