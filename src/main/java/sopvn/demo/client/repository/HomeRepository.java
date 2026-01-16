package sopvn.demo.client.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import sopvn.demo.client.dto.CategoryDto;
import sopvn.demo.client.dto.GameCardDto;
import sopvn.demo.client.dto.HomeKpiDto;
import sopvn.demo.client.dto.JackpotDto;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public class HomeRepository {

    private final JdbcTemplate jdbc;

    public HomeRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<CategoryDto> findActiveCategories() {
        String sql = """
            SELECT id, code, name, display_order
            FROM game.game_categories
            WHERE is_active = 1
            ORDER BY display_order ASC, id ASC
        """;
        return jdbc.query(sql, (rs, rowNum) -> {
            CategoryDto c = new CategoryDto();
            c.setId(rs.getLong("id"));
            c.setCode(rs.getString("code"));
            c.setName(rs.getString("name"));
            c.setDisplayOrder(rs.getInt("display_order"));
            return c;
        });
    }

    public List<GameCardDto> findNewGames(int limit) {
        String sql = """
            SELECT TOP (?)
                g.id, g.code, g.name, g.status,
                c.code AS category_code, c.name AS category_name,
                p.code AS provider_code, p.name AS provider_name,
                g.min_bet, g.max_bet,
                a.url AS thumbnail_url
            FROM game.games g
            JOIN game.game_categories c ON c.id = g.category_id
            JOIN game.game_providers p ON p.id = g.provider_id
            OUTER APPLY (
                SELECT TOP 1 url
                FROM game.game_assets
                WHERE game_id = g.id AND type = N'THUMBNAIL'
                ORDER BY sort_order ASC, id ASC
            ) a
            WHERE g.status = N'ACTIVE'
            ORDER BY g.created_at DESC, g.id DESC
        """;
        return jdbc.query(sql, new Object[]{limit}, gameCardRowMapper());
    }

    public List<GameCardDto> findHotGamesByStakeLast7Days(int limit) {
        // Hot = sum(total_stake) in last 7 days (fallback to newest if empty)
        String sql = """
            WITH hot AS (
                SELECT
                    gr.game_id,
                    SUM(CAST(b.total_stake AS BIGINT)) AS stake_sum
                FROM game.bets b
                JOIN game.game_rounds gr ON gr.id = b.round_id
                WHERE b.placed_at >= DATEADD(DAY, -7, SYSUTCDATETIME())
                GROUP BY gr.game_id
            )
            SELECT TOP (?)
                g.id, g.code, g.name, g.status,
                c.code AS category_code, c.name AS category_name,
                p.code AS provider_code, p.name AS provider_name,
                g.min_bet, g.max_bet,
                a.url AS thumbnail_url
            FROM hot h
            JOIN game.games g ON g.id = h.game_id
            JOIN game.game_categories c ON c.id = g.category_id
            JOIN game.game_providers p ON p.id = g.provider_id
            OUTER APPLY (
                SELECT TOP 1 url
                FROM game.game_assets
                WHERE game_id = g.id AND type = N'THUMBNAIL'
                ORDER BY sort_order ASC, id ASC
            ) a
            WHERE g.status = N'ACTIVE'
            ORDER BY h.stake_sum DESC, g.id DESC
        """;
        return jdbc.query(sql, new Object[]{limit}, gameCardRowMapper());
    }

    public List<JackpotDto> findJackpotsTop(int limit) {
        String sql = """
            SELECT TOP (?)
                g.id AS game_id,
                g.code AS game_code,
                g.name AS game_name,
                jp.pool_balance,
                jp.updated_at,
                a.url AS thumbnail_url
            FROM game.jackpot_pools jp
            JOIN game.games g ON g.id = jp.game_id
            OUTER APPLY (
                SELECT TOP 1 url
                FROM game.game_assets
                WHERE game_id = g.id AND type = N'THUMBNAIL'
                ORDER BY sort_order ASC, id ASC
            ) a
            WHERE g.status = N'ACTIVE'
            ORDER BY jp.pool_balance DESC, g.id DESC
        """;
        return jdbc.query(sql, new Object[]{limit}, (rs, rowNum) -> {
            JackpotDto j = new JackpotDto();
            j.setGameId(rs.getLong("game_id"));
            j.setGameCode(rs.getString("game_code"));
            j.setGameName(rs.getString("game_name"));
            j.setPoolBalance(rs.getLong("pool_balance"));
            j.setThumbnailUrl(rs.getString("thumbnail_url"));

            // datetime2 -> LocalDateTime
            LocalDateTime updated = rs.getObject("updated_at", LocalDateTime.class);
            j.setUpdatedAt(updated);
            return j;
        });
    }

    public HomeKpiDto loadKpi() {
        HomeKpiDto kpi = new HomeKpiDto();

        Long totalUsers = jdbc.queryForObject("SELECT COUNT(1) FROM core.users", Long.class);
        kpi.setTotalUsers(totalUsers == null ? 0L : totalUsers);

        Long roundsToday = jdbc.queryForObject(
                "SELECT COUNT(1) FROM game.game_rounds WHERE CAST(opened_at AS DATE) = CAST(SYSUTCDATETIME() AS DATE)",
                Long.class);
        kpi.setRoundsToday(roundsToday == null ? 0L : roundsToday);

        Long betCountToday = jdbc.queryForObject(
                "SELECT COUNT(1) FROM game.bets WHERE CAST(placed_at AS DATE) = CAST(SYSUTCDATETIME() AS DATE)",
                Long.class);
        kpi.setBetCountToday(betCountToday == null ? 0L : betCountToday);

        Long stakeSumToday = jdbc.queryForObject(
                "SELECT COALESCE(SUM(CAST(total_stake AS BIGINT)),0) FROM game.bets WHERE CAST(placed_at AS DATE) = CAST(SYSUTCDATETIME() AS DATE)",
                Long.class);
        kpi.setStakeSumToday(stakeSumToday == null ? 0L : stakeSumToday);

        return kpi;
    }

    private RowMapper<GameCardDto> gameCardRowMapper() {
        return new RowMapper<>() {
            @Override
            public GameCardDto mapRow(ResultSet rs, int rowNum) throws SQLException {
                GameCardDto g = new GameCardDto();
                g.setId(rs.getLong("id"));
                g.setCode(rs.getString("code"));
                g.setName(rs.getString("name"));
                g.setStatus(rs.getString("status"));

                g.setCategoryCode(rs.getString("category_code"));
                g.setCategoryName(rs.getString("category_name"));

                g.setProviderCode(rs.getString("provider_code"));
                g.setProviderName(rs.getString("provider_name"));

                g.setMinBet(rs.getLong("min_bet"));
                g.setMaxBet(rs.getLong("max_bet"));

                g.setThumbnailUrl(rs.getString("thumbnail_url"));
                return g;
            }
        };
    }
}
