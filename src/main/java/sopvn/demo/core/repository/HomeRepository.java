package sopvn.demo.core.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.core.dto.*;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Home-page data access using JPA (native SQL).
 *
 * We intentionally keep the SQL Server queries (OUTER APPLY, SYSUTCDATETIME, etc.)
 * because the capstone DB is SQL Server.
 */
@Repository
public class HomeRepository {

    @PersistenceContext
    private EntityManager em;

    // History DB (rounds/bets/results)
    @PersistenceContext(unitName = "history")
    private EntityManager historyEm;

    @Transactional(readOnly = true)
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
            var rows = em.createNativeQuery(sqlWithImages).getResultList();
            List<CategoryDto> out = new ArrayList<>();
            for (Object r0 : rows) {
                Object[] r = (Object[]) r0;
                CategoryDto c = new CategoryDto();
                c.setId(toLong(r[0]));
                c.setCode(toStr(r[1]));
                c.setName(toStr(r[2]));
                c.setDisplayOrder(toInt(r[3]));
                c.setIconUrl(toStr(r[4]));
                c.setBannerUrl(toStr(r[5]));
                out.add(c);
            }
            return out;
        } catch (Exception ex) {
            String sqlFallback = """
                SELECT id, code, name, display_order
                FROM game.game_categories
                WHERE is_active = 1
                ORDER BY display_order ASC, id ASC
            """;
            var rows = em.createNativeQuery(sqlFallback).getResultList();
            List<CategoryDto> out = new ArrayList<>();
            for (Object r0 : rows) {
                Object[] r = (Object[]) r0;
                CategoryDto c = new CategoryDto();
                c.setId(toLong(r[0]));
                c.setCode(toStr(r[1]));
                c.setName(toStr(r[2]));
                c.setDisplayOrder(toInt(r[3]));
                c.setIconUrl(null);
                c.setBannerUrl(null);
                out.add(c);
            }
            return out;
        }
    }

    @Transactional(readOnly = true)
    public List<GameCardDto> findNewGames(int limit) {
        String sql = """
            SELECT
                g.id, g.code, g.name, g.status,
                c.code AS category_code, c.name AS category_name,
                p.code AS provider_code, p.name AS provider_name,
                g.min_bet, g.max_bet,
                g.has_demo,
                COALESCE(NULLIF(NULLIF(g.thumbnail_url, N''), N'noimage.png'), a.url, N'/client/img/games/default.jpg') AS thumbnail_url,
                COALESCE(NULLIF(NULLIF(g.banner_url, N''), N'noimage.png'), ba.url, N'/client/img/banner/default.jpg') AS banner_url
            FROM game.games g
            JOIN game.game_categories c ON c.id = g.category_id
            JOIN game.game_providers p ON p.id = g.provider_id
            OUTER APPLY (
                SELECT TOP 1 url
                FROM game.game_assets
                WHERE game_id = g.id AND type = N'THUMBNAIL'
                ORDER BY sort_order ASC, id ASC
            ) a
            OUTER APPLY (
                SELECT TOP 1 url
                FROM game.game_assets
                WHERE game_id = g.id AND type = N'BANNER'
                ORDER BY sort_order ASC, id ASC
            ) ba
            WHERE g.status = N'ACTIVE'
            ORDER BY g.created_at DESC, g.id DESC
        """;

        try {
            return mapGameCards(em.createNativeQuery(sql).setMaxResults(limit).getResultList());
        } catch (Exception ex) {
            // Fallback when column g.thumbnail_url does not exist yet
            String sqlFallback = """
                SELECT
                    g.id, g.code, g.name, g.status,
                    c.code AS category_code, c.name AS category_name,
                    p.code AS provider_code, p.name AS provider_name,
                    g.min_bet, g.max_bet,
                    CAST(1 AS bit) AS has_demo,
                    COALESCE(NULLIF(a.url, N'noimage.png'), N'/client/img/games/default.jpg') AS thumbnail_url,
                    COALESCE(NULLIF(ba.url, N'noimage.png'), N'/client/img/banner/default.jpg') AS banner_url
                FROM game.games g
                JOIN game.game_categories c ON c.id = g.category_id
                JOIN game.game_providers p ON p.id = g.provider_id
                OUTER APPLY (
                    SELECT TOP 1 url
                    FROM game.game_assets
                    WHERE game_id = g.id AND type = N'THUMBNAIL'
                    ORDER BY sort_order ASC, id ASC
                ) a
                OUTER APPLY (
                    SELECT TOP 1 url
                    FROM game.game_assets
                    WHERE game_id = g.id AND type = N'BANNER'
                    ORDER BY sort_order ASC, id ASC
                ) ba
                WHERE g.status = N'ACTIVE'
                ORDER BY g.created_at DESC, g.id DESC
            """;
            return mapGameCards(em.createNativeQuery(sqlFallback).setMaxResults(limit).getResultList());
        }
    }

    /**
     * Featured games for a given category (used on home-page sections).
     */
    @Transactional(readOnly = true)
    public List<GameCardDto> findGamesByCategoryId(Long categoryId, int limit) {
        String sql = """
            SELECT
                g.id, g.code, g.name, g.status,
                c.code AS category_code, c.name AS category_name,
                p.code AS provider_code, p.name AS provider_name,
                g.min_bet, g.max_bet,
                g.has_demo,
                COALESCE(NULLIF(NULLIF(g.thumbnail_url, N''), N'noimage.png'), a.url, N'/client/img/games/default.jpg') AS thumbnail_url,
                COALESCE(NULLIF(NULLIF(g.banner_url, N''), N'noimage.png'), ba.url, N'/client/img/banner/default.jpg') AS banner_url
            FROM game.games g
            JOIN game.game_categories c ON c.id = g.category_id
            JOIN game.game_providers p ON p.id = g.provider_id
            OUTER APPLY (
                SELECT TOP 1 url
                FROM game.game_assets
                WHERE game_id = g.id AND type = N'THUMBNAIL'
                ORDER BY sort_order ASC, id ASC
            ) a
            OUTER APPLY (
                SELECT TOP 1 url
                FROM game.game_assets
                WHERE game_id = g.id AND type = N'BANNER'
                ORDER BY sort_order ASC, id ASC
            ) ba
            WHERE g.status = N'ACTIVE'
              AND g.category_id = ?
            ORDER BY g.created_at DESC, g.id DESC
        """;
        try {
            return mapGameCards(em.createNativeQuery(sql)
                    .setParameter(1, categoryId)
                    .setMaxResults(limit)
                    .getResultList());
        } catch (Exception ex) {
            String sqlFallback = """
                SELECT
                    g.id, g.code, g.name, g.status,
                    c.code AS category_code, c.name AS category_name,
                    p.code AS provider_code, p.name AS provider_name,
                    g.min_bet, g.max_bet,
                    CAST(1 AS bit) AS has_demo,
                    COALESCE(NULLIF(a.url, N'noimage.png'), N'/client/img/games/default.jpg') AS thumbnail_url,
                    COALESCE(NULLIF(ba.url, N'noimage.png'), N'/client/img/banner/default.jpg') AS banner_url
                FROM game.games g
                JOIN game.game_categories c ON c.id = g.category_id
                JOIN game.game_providers p ON p.id = g.provider_id
                OUTER APPLY (
                    SELECT TOP 1 url
                    FROM game.game_assets
                    WHERE game_id = g.id AND type = N'THUMBNAIL'
                    ORDER BY sort_order ASC, id ASC
                ) a
                OUTER APPLY (
                    SELECT TOP 1 url
                    FROM game.game_assets
                    WHERE game_id = g.id AND type = N'BANNER'
                    ORDER BY sort_order ASC, id ASC
                ) ba
                WHERE g.status = N'ACTIVE'
                  AND g.category_id = ?
                ORDER BY g.created_at DESC, g.id DESC
            """;
            return mapGameCards(em.createNativeQuery(sqlFallback)
                    .setParameter(1, categoryId)
                    .setMaxResults(limit)
                    .getResultList());
        }
    }

    /**
     * Games inside one provider lobby, optionally narrowed by category.
     * Used by the front-end lobby modal opened from the mega menu/category area.
     */
    @Transactional(readOnly = true)
    public List<GameCardDto> findGamesByCategoryAndProvider(Long categoryId, Long providerId, int limit) {
        String categoryCondition = categoryId != null ? " AND g.category_id = ? " : "";
        String sql = """
            SELECT
                g.id, g.code, g.name, g.status,
                c.code AS category_code, c.name AS category_name,
                p.code AS provider_code, p.name AS provider_name,
                g.min_bet, g.max_bet,
                g.has_demo,
                COALESCE(NULLIF(NULLIF(g.thumbnail_url, N''), N'noimage.png'), a.url, N'/client/img/games/default.jpg') AS thumbnail_url,
                COALESCE(NULLIF(NULLIF(g.banner_url, N''), N'noimage.png'), ba.url, N'/client/img/banner/default.jpg') AS banner_url
            FROM game.games g
            JOIN game.game_categories c ON c.id = g.category_id
            JOIN game.game_providers p ON p.id = g.provider_id
            OUTER APPLY (
                SELECT TOP 1 url
                FROM game.game_assets
                WHERE game_id = g.id AND type = N'THUMBNAIL'
                ORDER BY sort_order ASC, id ASC
            ) a
            OUTER APPLY (
                SELECT TOP 1 url
                FROM game.game_assets
                WHERE game_id = g.id AND type = N'BANNER'
                ORDER BY sort_order ASC, id ASC
            ) ba
            WHERE g.status = N'ACTIVE'
              AND p.id = ?
        """ + categoryCondition + """
            ORDER BY g.created_at DESC, g.id DESC
        """;
        try {
            var q = em.createNativeQuery(sql);
            q.setParameter(1, providerId);
            if (categoryId != null) q.setParameter(2, categoryId);
            return mapGameCards(q.setMaxResults(limit).getResultList());
        } catch (Exception ex) {
            String sqlFallback = """
                SELECT
                    g.id, g.code, g.name, g.status,
                    c.code AS category_code, c.name AS category_name,
                    p.code AS provider_code, p.name AS provider_name,
                    g.min_bet, g.max_bet,
                    CAST(1 AS bit) AS has_demo,
                    COALESCE(NULLIF(a.url, N'noimage.png'), N'/client/img/games/default.jpg') AS thumbnail_url,
                    COALESCE(NULLIF(ba.url, N'noimage.png'), N'/client/img/banner/default.jpg') AS banner_url
                FROM game.games g
                JOIN game.game_categories c ON c.id = g.category_id
                JOIN game.game_providers p ON p.id = g.provider_id
                OUTER APPLY (
                    SELECT TOP 1 url
                    FROM game.game_assets
                    WHERE game_id = g.id AND type = N'THUMBNAIL'
                    ORDER BY sort_order ASC, id ASC
                ) a
                OUTER APPLY (
                    SELECT TOP 1 url
                    FROM game.game_assets
                    WHERE game_id = g.id AND type = N'BANNER'
                    ORDER BY sort_order ASC, id ASC
                ) ba
                WHERE g.status = N'ACTIVE'
                  AND p.id = ?
            """ + categoryCondition + """
                ORDER BY g.created_at DESC, g.id DESC
            """;
            var q2 = em.createNativeQuery(sqlFallback);
            q2.setParameter(1, providerId);
            if (categoryId != null) q2.setParameter(2, categoryId);
            return mapGameCards(q2.setMaxResults(limit).getResultList());
        }
    }

    @Transactional(readOnly = true)
    public List<GameCardDto> findHotGamesByStakeLast7Days(int limit) {
        // IMPORTANT: bets/rounds live in History DB, while games/catalog live in Core DB.
        // So we first compute hot game_ids in History, then fetch card info from Core.
        @SuppressWarnings("unchecked")
        List<Object[]> hotRows = historyEm.createNativeQuery("""
                SELECT TOP (?)
                    gr.game_id,
                    SUM(CAST(b.total_stake AS BIGINT)) AS stake_sum
                FROM game.bets b
                JOIN game.game_rounds gr ON gr.id = b.round_id
                WHERE b.placed_at >= DATEADD(DAY, -7, SYSUTCDATETIME())
                GROUP BY gr.game_id
                ORDER BY stake_sum DESC
                """)
            .setParameter(1, limit)
            .getResultList();

        if (hotRows == null || hotRows.isEmpty()) {
            // fallback: newest active games
            return findNewestActiveGames(limit);
        }

        // Build ordered list of ids
        List<Long> ids = new ArrayList<>();
        for (Object[] r : hotRows) ids.add(((Number) r[0]).longValue());

        // Preserve order using CASE
        StringBuilder order = new StringBuilder();
        order.append("CASE g.id ");
        for (int i = 0; i < ids.size(); i++) {
            order.append(" WHEN ").append(ids.get(i)).append(" THEN ").append(i);
        }
        order.append(" ELSE ").append(ids.size()).append(" END");

        // NOTE: Hibernate does NOT reliably expand collection parameters for native SQL IN (:ids).
        // Build positional placeholders (?, ?, ...) to avoid "IN (?)" and keep SQL Server happy.
        String inPlaceholders = String.join(",", java.util.Collections.nCopies(ids.size(), "?"));

        String sqlCards = """
            SELECT
                g.id, g.code, g.name, g.status,
                c.code AS category_code, c.name AS category_name,
                p.code AS provider_code, p.name AS provider_name,
                g.min_bet, g.max_bet,
                g.has_demo,
                COALESCE(NULLIF(NULLIF(g.thumbnail_url, N''), N'noimage.png'), a.url, N'/client/img/games/default.jpg') AS thumbnail_url,
                COALESCE(NULLIF(NULLIF(g.banner_url, N''), N'noimage.png'), ba.url, N'/client/img/banner/default.jpg') AS banner_url
            FROM game.games g
            JOIN game.game_categories c ON c.id = g.category_id
            JOIN game.game_providers p ON p.id = g.provider_id
            OUTER APPLY (
                SELECT TOP 1 url
                FROM game.game_assets
                WHERE game_id = g.id AND type = N'THUMBNAIL'
                ORDER BY sort_order ASC, id ASC
            ) a
            OUTER APPLY (
                SELECT TOP 1 url
                FROM game.game_assets
                WHERE game_id = g.id AND type = N'BANNER'
                ORDER BY sort_order ASC, id ASC
            ) ba
            WHERE g.status = N'ACTIVE'
              AND g.id IN (""" + inPlaceholders + ")\n" +
            " ORDER BY " + order;

        try {
            var q = em.createNativeQuery(sqlCards);
            for (int i = 0; i < ids.size(); i++) {
                q.setParameter(i + 1, ids.get(i));
            }
            return mapGameCards(q.getResultList());
        } catch (Exception ex) {
            // Fallback when column g.thumbnail_url does not exist yet
            String sqlFallback = """
                SELECT
                    g.id, g.code, g.name, g.status,
                    c.code AS category_code, c.name AS category_name,
                    p.code AS provider_code, p.name AS provider_name,
                    g.min_bet, g.max_bet,
                    CAST(1 AS bit) AS has_demo,
                    COALESCE(NULLIF(a.url, N'noimage.png'), N'/client/img/games/default.jpg') AS thumbnail_url,
                    COALESCE(NULLIF(ba.url, N'noimage.png'), N'/client/img/banner/default.jpg') AS banner_url
                FROM game.games g
                JOIN game.game_categories c ON c.id = g.category_id
                JOIN game.game_providers p ON p.id = g.provider_id
                OUTER APPLY (
                    SELECT TOP 1 url
                    FROM game.game_assets
                    WHERE game_id = g.id AND type = N'THUMBNAIL'
                    ORDER BY sort_order ASC, id ASC
                ) a
                OUTER APPLY (
                    SELECT TOP 1 url
                    FROM game.game_assets
                    WHERE game_id = g.id AND type = N'BANNER'
                    ORDER BY sort_order ASC, id ASC
                ) ba
                WHERE g.status = N'ACTIVE'
                  AND g.id IN (""" + inPlaceholders + ")\n" +
                " ORDER BY " + order;
            var q2 = em.createNativeQuery(sqlFallback);
            for (int i = 0; i < ids.size(); i++) {
                q2.setParameter(i + 1, ids.get(i));
            }
            return mapGameCards(q2.getResultList());
        }
    }

    // Helper for hot-games fallback
    private List<GameCardDto> findNewestActiveGames(int limit) {
        String sql = """
            SELECT
                g.id, g.code, g.name, g.status,
                c.code AS category_code, c.name AS category_name,
                p.code AS provider_code, p.name AS provider_name,
                g.min_bet, g.max_bet,
                g.has_demo,
                COALESCE(NULLIF(NULLIF(g.thumbnail_url, N''), N'noimage.png'), a.url, N'/client/img/games/default.jpg') AS thumbnail_url,
                COALESCE(NULLIF(NULLIF(g.banner_url, N''), N'noimage.png'), ba.url, N'/client/img/banner/default.jpg') AS banner_url
            FROM game.games g
            JOIN game.game_categories c ON c.id = g.category_id
            JOIN game.game_providers p ON p.id = g.provider_id
            OUTER APPLY (
                SELECT TOP 1 url
                FROM game.game_assets
                WHERE game_id = g.id AND type = N'THUMBNAIL'
                ORDER BY sort_order ASC, id ASC
            ) a
            OUTER APPLY (
                SELECT TOP 1 url
                FROM game.game_assets
                WHERE game_id = g.id AND type = N'BANNER'
                ORDER BY sort_order ASC, id ASC
            ) ba
            WHERE g.status = N'ACTIVE'
            ORDER BY g.created_at DESC, g.id DESC
        """;
        try {
            return mapGameCards(em.createNativeQuery(sql).setMaxResults(limit).getResultList());
        } catch (Exception ex) {
            String sqlFallback = """
                SELECT
                    g.id, g.code, g.name, g.status,
                    c.code AS category_code, c.name AS category_name,
                    p.code AS provider_code, p.name AS provider_name,
                    g.min_bet, g.max_bet,
                    CAST(1 AS bit) AS has_demo,
                    COALESCE(NULLIF(a.url, N'noimage.png'), N'/client/img/games/default.jpg') AS thumbnail_url,
                    COALESCE(NULLIF(ba.url, N'noimage.png'), N'/client/img/banner/default.jpg') AS banner_url
                FROM game.games g
                JOIN game.game_categories c ON c.id = g.category_id
                JOIN game.game_providers p ON p.id = g.provider_id
                OUTER APPLY (
                    SELECT TOP 1 url
                    FROM game.game_assets
                    WHERE game_id = g.id AND type = N'THUMBNAIL'
                    ORDER BY sort_order ASC, id ASC
                ) a
                OUTER APPLY (
                    SELECT TOP 1 url
                    FROM game.game_assets
                    WHERE game_id = g.id AND type = N'BANNER'
                    ORDER BY sort_order ASC, id ASC
                ) ba
                WHERE g.status = N'ACTIVE'
                ORDER BY g.created_at DESC, g.id DESC
            """;
            return mapGameCards(em.createNativeQuery(sqlFallback).setMaxResults(limit).getResultList());
        }
    }

    @Transactional(readOnly = true)
    public List<JackpotDto> findJackpotsTop(int limit) {
        String sql = """
            SELECT
                g.id AS game_id,
                g.code AS game_code,
                g.name AS game_name,
                jp.pool_balance,
                jp.updated_at,
                COALESCE(NULLIF(NULLIF(g.thumbnail_url, N''), N'noimage.png'), a.url, N'/client/img/games/default.jpg') AS thumbnail_url
            FROM game.jackpot_pools jp
            JOIN game.games g ON g.id = jp.game_id
            OUTER APPLY (
                SELECT TOP 1 url
                FROM game.game_assets
                WHERE game_id = g.id AND type = N'THUMBNAIL'
                ORDER BY sort_order ASC, id ASC
            ) a
            OUTER APPLY (
                SELECT TOP 1 url
                FROM game.game_assets
                WHERE game_id = g.id AND type = N'BANNER'
                ORDER BY sort_order ASC, id ASC
            ) ba
            WHERE g.status = N'ACTIVE'
            ORDER BY jp.pool_balance DESC, g.id DESC
        """;
        try {
            return mapJackpots(em.createNativeQuery(sql).setMaxResults(limit).getResultList(), true);
        } catch (Exception ex) {
            String sqlFallback = """
                SELECT
                    g.id AS game_id,
                    g.code AS game_code,
                    g.name AS game_name,
                    jp.pool_balance,
                    jp.updated_at,
                    COALESCE(NULLIF(a.url, N'noimage.png'), N'/client/img/games/default.jpg') AS thumbnail_url
                FROM game.jackpot_pools jp
                JOIN game.games g ON g.id = jp.game_id
                OUTER APPLY (
                    SELECT TOP 1 url
                    FROM game.game_assets
                    WHERE game_id = g.id AND type = N'THUMBNAIL'
                    ORDER BY sort_order ASC, id ASC
                ) a
                OUTER APPLY (
                    SELECT TOP 1 url
                    FROM game.game_assets
                    WHERE game_id = g.id AND type = N'BANNER'
                    ORDER BY sort_order ASC, id ASC
                ) ba
                WHERE g.status = N'ACTIVE'
                ORDER BY jp.pool_balance DESC, g.id DESC
            """;
            return mapJackpots(em.createNativeQuery(sqlFallback).setMaxResults(limit).getResultList(), false);
        }
    }

    /**
     * Jackpot list for a given category code (e.g. SLOTS).
     *
     * Home "Jackpot" section should be able to show ALL games in the
     * Slots (Nổ hũ) category, not only games that currently have a row in
     * {@code game.jackpot_pools}. Therefore we LEFT JOIN jackpot_pools and
     * COALESCE pool_balance to 0.
     */
    @Transactional(readOnly = true)
    public List<JackpotDto> findJackpotsByCategoryCode(String categoryCode, int limit) {
        String sql = """
            SELECT
                g.id AS game_id,
                g.code AS game_code,
                g.name AS game_name,
                COALESCE(jp.pool_balance, 0) AS pool_balance,
                jp.updated_at,
                COALESCE(NULLIF(NULLIF(g.thumbnail_url, N''), N'noimage.png'), a.url, N'/client/img/games/default.jpg') AS thumbnail_url
            FROM game.games g
            JOIN game.game_categories c ON c.id = g.category_id
            LEFT JOIN game.jackpot_pools jp ON jp.game_id = g.id
            OUTER APPLY (
                SELECT TOP 1 url
                FROM game.game_assets
                WHERE game_id = g.id AND type = N'THUMBNAIL'
                ORDER BY sort_order ASC, id ASC
            ) a
            OUTER APPLY (
                SELECT TOP 1 url
                FROM game.game_assets
                WHERE game_id = g.id AND type = N'BANNER'
                ORDER BY sort_order ASC, id ASC
            ) ba
            WHERE g.status = N'ACTIVE'
              AND c.is_active = 1
              AND c.code = ?
            ORDER BY COALESCE(jp.pool_balance, 0) DESC, g.id DESC
        """;

        try {
            return mapJackpots(em.createNativeQuery(sql)
                    .setParameter(1, categoryCode)
                    .setMaxResults(limit)
                    .getResultList(), true);
        } catch (Exception ex) {
            String sqlFallback = """
                SELECT
                    g.id AS game_id,
                    g.code AS game_code,
                    g.name AS game_name,
                    COALESCE(jp.pool_balance, 0) AS pool_balance,
                    jp.updated_at,
                    COALESCE(NULLIF(a.url, N'noimage.png'), N'/client/img/games/default.jpg') AS thumbnail_url
                FROM game.games g
                JOIN game.game_categories c ON c.id = g.category_id
                LEFT JOIN game.jackpot_pools jp ON jp.game_id = g.id
                OUTER APPLY (
                    SELECT TOP 1 url
                    FROM game.game_assets
                    WHERE game_id = g.id AND type = N'THUMBNAIL'
                    ORDER BY sort_order ASC, id ASC
                ) a
                OUTER APPLY (
                    SELECT TOP 1 url
                    FROM game.game_assets
                    WHERE game_id = g.id AND type = N'BANNER'
                    ORDER BY sort_order ASC, id ASC
                ) ba
                WHERE g.status = N'ACTIVE'
                  AND c.is_active = 1
                  AND c.code = ?
                ORDER BY COALESCE(jp.pool_balance, 0) DESC, g.id DESC
            """;

            return mapJackpots(em.createNativeQuery(sqlFallback)
                    .setParameter(1, categoryCode)
                    .setMaxResults(limit)
                    .getResultList(), false);
        }
    }

    /**
     * Provider "lobbies" per category, used for mega-menu + home lobby grid.
     * A provider is shown if it has at least 1 ACTIVE game in that category.
     */
    @Transactional(readOnly = true)
    public List<ProviderLobbyDto> findLobbiesByCategoryId(Long categoryId, int limit) {
        String sql = """
            SELECT
                p.id, p.code, p.name,
                p.logo_url,
                p.banner_url,
                COUNT(1) AS game_count
            FROM game.games g
            JOIN game.game_providers p ON p.id = g.provider_id
            WHERE g.category_id = ?
              AND g.status = N'ACTIVE'
              AND p.is_active = 1
            GROUP BY p.id, p.code, p.name, p.logo_url, p.banner_url
            ORDER BY COUNT(1) DESC, p.name ASC
        """;
        try {
            var rows = em.createNativeQuery(sql)
                    .setParameter(1, categoryId)
                    .setMaxResults(limit)
                    .getResultList();
            List<ProviderLobbyDto> out = new ArrayList<>();
            for (Object r0 : rows) {
                Object[] r = (Object[]) r0;
                ProviderLobbyDto l = new ProviderLobbyDto();
                l.setId(toLong(r[0]));
                l.setCode(toStr(r[1]));
                l.setName(toStr(r[2]));
                l.setLogoUrl(toStr(r[3]));
                l.setBannerUrl(toStr(r[4]));
                l.setGameCount(toLong(r[5]));
                out.add(l);
            }
            return out;
        } catch (Exception ex) {
            String sqlFallback = """
                SELECT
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
            var rows = em.createNativeQuery(sqlFallback)
                    .setParameter(1, categoryId)
                    .setMaxResults(limit)
                    .getResultList();
            List<ProviderLobbyDto> out = new ArrayList<>();
            for (Object r0 : rows) {
                Object[] r = (Object[]) r0;
                ProviderLobbyDto l = new ProviderLobbyDto();
                l.setId(toLong(r[0]));
                l.setCode(toStr(r[1]));
                l.setName(toStr(r[2]));
                l.setLogoUrl(null);
                l.setGameCount(toLong(r[3]));
                out.add(l);
            }
            return out;
        }
    }

    @Transactional(readOnly = true)
    public List<PromotionDto> findActivePromotions(int limit) {
        String sql = """
            SELECT
                id, code, name,
                thumbnail_url,
                banner_url,
                description,
                start_at,
                end_at
            FROM promo.promotions
            WHERE is_active = 1
              AND start_at <= CURRENT_TIMESTAMP
              AND end_at   >= CURRENT_TIMESTAMP
            ORDER BY start_at DESC, id DESC
        """;
        var rows = em.createNativeQuery(sql)
                .setMaxResults(limit)
                .getResultList();
        List<PromotionDto> out = new ArrayList<>();
        for (Object r0 : rows) {
            Object[] r = (Object[]) r0;
            PromotionDto p = new PromotionDto();
            p.setId(toLong(r[0]));
            p.setCode(toStr(r[1]));
            p.setName(toStr(r[2]));
            p.setThumbnailUrl(toStr(r[3]));
            p.setBannerUrl(toStr(r[4]));
            p.setDescription(toStr(r[5]));
            p.setStartAt(toLdt(r[6]));
            p.setEndAt(toLdt(r[7]));
            out.add(p);
        }
        return out;
    }

    @Transactional(readOnly = true)
    public HomeKpiDto loadKpi() {
        HomeKpiDto kpi = new HomeKpiDto();

        kpi.setTotalUsers(toLong(em.createNativeQuery("SELECT COUNT(1) FROM core.users").getSingleResult()));

        // rounds/bets live in History DB
        kpi.setRoundsToday(toLong(historyEm.createNativeQuery(
                        "SELECT COUNT(1) FROM game.game_rounds WHERE CAST(opened_at AS DATE) = CAST(SYSUTCDATETIME() AS DATE)")
                .getSingleResult()));

        kpi.setBetCountToday(toLong(historyEm.createNativeQuery(
                        "SELECT COUNT(1) FROM game.bets WHERE CAST(placed_at AS DATE) = CAST(SYSUTCDATETIME() AS DATE)")
                .getSingleResult()));

        kpi.setStakeSumToday(toLong(historyEm.createNativeQuery(
                        "SELECT COALESCE(SUM(CAST(total_stake AS BIGINT)),0) FROM game.bets WHERE CAST(placed_at AS DATE) = CAST(SYSUTCDATETIME() AS DATE)")
                .getSingleResult()));

        return kpi;
    }

    // ===== mapping helpers =====

    private List<GameCardDto> mapGameCards(List<?> rows) {
        List<GameCardDto> out = new ArrayList<>();
        for (Object r0 : rows) {
            Object[] r = (Object[]) r0;
            GameCardDto g = new GameCardDto();
            g.setId(toLong(r[0]));
            g.setCode(toStr(r[1]));
            g.setName(toStr(r[2]));
            g.setStatus(toStr(r[3]));
            g.setCategoryCode(toStr(r[4]));
            g.setCategoryName(toStr(r[5]));
            g.setProviderCode(toStr(r[6]));
            g.setProviderName(toStr(r[7]));
            g.setMinBet(toLong(r[8]));
            g.setMaxBet(toLong(r[9]));
            g.setHasDemo(toBool(r[10]));
            g.setThumbnailUrl(toStr(r[11]));
            g.setBannerUrl(toStr(r[12]));
            out.add(g);
        }
        attachActiveTags(out);
        return out;
    }

    /**
     * Enrich every game card with active tag codes/names from game.game_tag_map.
     * The catalog queries stay backward-compatible because tags are loaded separately.
     */
    private void attachActiveTags(List<GameCardDto> games) {
        if (games == null || games.isEmpty()) return;

        String ids = games.stream()
                .map(GameCardDto::getId)
                .filter(id -> id != null && id > 0)
                .distinct()
                .map(String::valueOf)
                .collect(Collectors.joining(","));

        for (GameCardDto game : games) {
            if (game != null) {
                game.setTagCodes("");
                game.setTagNames("");
            }
        }
        if (ids.isBlank()) return;

        String sql = """
            SELECT m.game_id, t.code, t.name
            FROM game.game_tag_map m
            JOIN game.game_tags t ON t.id = m.tag_id
            WHERE t.active = 1
              AND m.game_id IN (""" + ids + ") ORDER BY m.game_id, t.name, t.id";

        try {
            Map<Long, List<String>> codes = new LinkedHashMap<>();
            Map<Long, List<String>> names = new LinkedHashMap<>();
            for (Object row0 : em.createNativeQuery(sql).getResultList()) {
                Object[] row = (Object[]) row0;
                Long gameId = toLong(row[0]);
                if (gameId == null) continue;
                codes.computeIfAbsent(gameId, ignored -> new ArrayList<>()).add(toStr(row[1]));
                names.computeIfAbsent(gameId, ignored -> new ArrayList<>()).add(toStr(row[2]));
            }
            for (GameCardDto game : games) {
                if (game == null || game.getId() == null) continue;
                game.setTagCodes(String.join(",", codes.getOrDefault(game.getId(), List.of())));
                game.setTagNames(String.join(",", names.getOrDefault(game.getId(), List.of())));
            }
        } catch (Exception ignored) {
            // Old databases without game_tag_map/game_tags still render the game catalog normally.
        }
    }

    private List<JackpotDto> mapJackpots(List<?> rows, boolean hasCoalesce) {
        // both queries share the same column order
        List<JackpotDto> out = new ArrayList<>();
        for (Object r0 : rows) {
            Object[] r = (Object[]) r0;
            JackpotDto j = new JackpotDto();
            j.setGameId(toLong(r[0]));
            j.setGameCode(toStr(r[1]));
            j.setGameName(toStr(r[2]));
            j.setPoolBalance(toLong(r[3]));
            j.setUpdatedAt(toLdt(r[4]));
            j.setThumbnailUrl(toStr(r[5]));
            out.add(j);
        }
        return out;
    }

    private static Boolean toBool(Object o) {
        if (o == null) return Boolean.FALSE;
        if (o instanceof Boolean b) return b;
        if (o instanceof Number n) return n.intValue() != 0;
        String s = String.valueOf(o).trim();
        return "1".equals(s) || "true".equalsIgnoreCase(s) || "yes".equalsIgnoreCase(s);
    }

    private static String toStr(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private static long toLong(Object o) {
        if (o == null) return 0L;
        if (o instanceof Number n) return n.longValue();
        try {
            return Long.parseLong(String.valueOf(o));
        } catch (Exception e) {
            return 0L;
        }
    }

    private static int toInt(Object o) {
        if (o == null) return 0;
        if (o instanceof Number n) return n.intValue();
        try {
            return Integer.parseInt(String.valueOf(o));
        } catch (Exception e) {
            return 0;
        }
    }

    private static LocalDateTime toLdt(Object o) {
        if (o == null) return null;
        if (o instanceof LocalDateTime ldt) return ldt;
        if (o instanceof Timestamp ts) return ts.toLocalDateTime();
        // Hibernate may return java.sql.Date or java.util.Date
        if (o instanceof java.util.Date d) return new Timestamp(d.getTime()).toLocalDateTime();
        return null;
    }
}
