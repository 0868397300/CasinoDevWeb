package sopvn.demo.client.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Repository;
import sopvn.demo.client.dto.CategoryDto;
import sopvn.demo.client.dto.GameCardDto;
import sopvn.demo.client.dto.HomeKpiDto;
import sopvn.demo.client.dto.JackpotDto;
import sopvn.demo.client.dto.ProviderLobbyDto;
import sopvn.demo.client.dto.PromotionDto;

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
        // Prefer UI fields (icon_url/banner_url). If the user's DB is still the base script,
        // fall back gracefully without failing the whole site.
        String sqlWithImages = """
            SELECT id, code, name, display_order,
                   icon_url,
                   banner_url
            FROM game.game_categories
            WHERE is_active = 1
            ORDER BY display_order ASC, id ASC
        """;
        try {
            return jdbc.query(sqlWithImages, (rs, rowNum) -> {
                CategoryDto c = new CategoryDto();
                c.setId(rs.getLong("id"));
                c.setCode(rs.getString("code"));
                c.setName(rs.getString("name"));
                c.setDisplayOrder(rs.getInt("display_order"));
                c.setIconUrl(rs.getString("icon_url"));
                c.setBannerUrl(rs.getString("banner_url"));
                return c;
            });
        } catch (DataAccessException ex) {
            String sqlFallback = """
                SELECT id, code, name, display_order
                FROM game.game_categories
                WHERE is_active = 1
                ORDER BY display_order ASC, id ASC
            """;
            return jdbc.query(sqlFallback, (rs, rowNum) -> {
                CategoryDto c = new CategoryDto();
                c.setId(rs.getLong("id"));
                c.setCode(rs.getString("code"));
                c.setName(rs.getString("name"));
                c.setDisplayOrder(rs.getInt("display_order"));
                c.setIconUrl(null);
                c.setBannerUrl(null);
                return c;
            });
        }
    }

    public List<GameCardDto> findNewGames(int limit) {
        String sql = """
            SELECT TOP (?)
                g.id, g.code, g.name, g.status,
                c.code AS category_code, c.name AS category_name,
                p.code AS provider_code, p.name AS provider_name,
                g.min_bet, g.max_bet,
                COALESCE(g.thumbnail_url, a.url) AS thumbnail_url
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
        try {
            return jdbc.query(sql, new Object[]{limit}, gameCardRowMapper());
        } catch (DataAccessException ex) {
            // Fallback when column g.thumbnail_url does not exist yet
            String sqlFallback = """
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
            return jdbc.query(sqlFallback, new Object[]{limit}, gameCardRowMapper());
        }
    }

    /**
     * Featured games for a given category (used on home-page sections).
     */
    public List<GameCardDto> findGamesByCategoryId(Long categoryId, int limit) {
        String sql = """
            SELECT TOP (?)
                g.id, g.code, g.name, g.status,
                c.code AS category_code, c.name AS category_name,
                p.code AS provider_code, p.name AS provider_name,
                g.min_bet, g.max_bet,
                COALESCE(g.thumbnail_url, a.url) AS thumbnail_url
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
              AND g.category_id = ?
            ORDER BY g.created_at DESC, g.id DESC
        """;
        try {
            return jdbc.query(sql, new Object[]{limit, categoryId}, gameCardRowMapper());
        } catch (DataAccessException ex) {
            String sqlFallback = """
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
                  AND g.category_id = ?
                ORDER BY g.created_at DESC, g.id DESC
            """;
            return jdbc.query(sqlFallback, new Object[]{limit, categoryId}, gameCardRowMapper());
        }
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
                COALESCE(g.thumbnail_url, a.url) AS thumbnail_url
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
        try {
            return jdbc.query(sql, new Object[]{limit}, gameCardRowMapper());
        } catch (DataAccessException ex) {
            // Fallback when column g.thumbnail_url does not exist yet
            String sqlFallback = """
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
            return jdbc.query(sqlFallback, new Object[]{limit}, gameCardRowMapper());
        }
    }

    public List<JackpotDto> findJackpotsTop(int limit) {
        String sql = """
            SELECT TOP (?)
                g.id AS game_id,
                g.code AS game_code,
                g.name AS game_name,
                jp.pool_balance,
                jp.updated_at,
                COALESCE(g.thumbnail_url, a.url) AS thumbnail_url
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
        try {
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
        } catch (DataAccessException ex) {
            String sqlFallback = """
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
            return jdbc.query(sqlFallback, new Object[]{limit}, (rs, rowNum) -> {
                JackpotDto j = new JackpotDto();
                j.setGameId(rs.getLong("game_id"));
                j.setGameCode(rs.getString("game_code"));
                j.setGameName(rs.getString("game_name"));
                j.setPoolBalance(rs.getLong("pool_balance"));
                j.setThumbnailUrl(rs.getString("thumbnail_url"));
                LocalDateTime updated = rs.getObject("updated_at", LocalDateTime.class);
                j.setUpdatedAt(updated);
                return j;
            });
        }
    }

    /**
     * Provider "lobbies" per category, used for mega-menu + home lobby grid.
     * A provider is shown if it has at least 1 ACTIVE game in that category.
     */
    public List<ProviderLobbyDto> findLobbiesByCategoryId(Long categoryId, int limit) {
        String sql = """
            SELECT TOP (?)
                p.id, p.code, p.name,
                p.logo_url,
                COUNT(1) AS game_count
            FROM game.games g
            JOIN game.game_providers p ON p.id = g.provider_id
            WHERE g.category_id = ?
              AND g.status = N'ACTIVE'
              AND p.is_active = 1
            GROUP BY p.id, p.code, p.name, p.logo_url
            ORDER BY COUNT(1) DESC, p.name ASC
        """;
        try {
            return jdbc.query(sql, new Object[]{limit, categoryId}, (rs, rowNum) -> {
                ProviderLobbyDto l = new ProviderLobbyDto();
                l.setId(rs.getLong("id"));
                l.setCode(rs.getString("code"));
                l.setName(rs.getString("name"));
                l.setLogoUrl(rs.getString("logo_url"));
                l.setGameCount(rs.getLong("game_count"));
                return l;
            });
        } catch (DataAccessException ex) {
            String sqlFallback = """
                SELECT TOP (?)
                    p.id, p.code, p.name,
                    COUNT(1) AS game_count
                FROM game.games g
                JOIN game.game_providers p ON p.id = g.provider_id
                WHERE g.category_id = ?
                  AND g.status = N'ACTIVE'
                  AND p.is_active = 1
                GROUP BY p.id, p.code, p.name
                ORDER BY COUNT(1) DESC, p.name ASC
            """;
            return jdbc.query(sqlFallback, new Object[]{limit, categoryId}, (rs, rowNum) -> {
                ProviderLobbyDto l = new ProviderLobbyDto();
                l.setId(rs.getLong("id"));
                l.setCode(rs.getString("code"));
                l.setName(rs.getString("name"));
                l.setLogoUrl(null);
                l.setGameCount(rs.getLong("game_count"));
                return l;
            });
        }
    }

    public List<PromotionDto> findActivePromotions(int limit) {
        String sql = """
            SELECT TOP (?)
                id, code, name,
                thumbnail_url,
                banner_url,
                description,
                start_at,
                end_at
            FROM promo.promotions
            WHERE is_active = 1
              AND start_at <= SYSUTCDATETIME()
              AND end_at   >= SYSUTCDATETIME()
            ORDER BY start_at DESC, id DESC
        """;
        return jdbc.query(sql, new Object[]{limit}, (rs, rowNum) -> {
            PromotionDto p = new PromotionDto();
            p.setId(rs.getLong("id"));
            p.setCode(rs.getString("code"));
            p.setName(rs.getString("name"));
            p.setThumbnailUrl(rs.getString("thumbnail_url"));
            p.setBannerUrl(rs.getString("banner_url"));
            p.setDescription(rs.getString("description"));
            p.setStartAt(rs.getObject("start_at", LocalDateTime.class));
            p.setEndAt(rs.getObject("end_at", LocalDateTime.class));
            return p;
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
