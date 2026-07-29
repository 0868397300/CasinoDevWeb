package sopvn.demo.client.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.client.viewmodel.FavoriteCenterVm;
import sopvn.demo.client.viewmodel.FavoriteGameVm;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class UserFavoriteGameService {

    @PersistenceContext(unitName = "core")
    private EntityManager em;

    @Transactional(readOnly = true)
    public FavoriteCenterVm build(long userId) {
        FavoriteCenterVm vm = new FavoriteCenterVm();
        List<FavoriteGameVm> games = findFavorites(userId, 80);
        vm.setGames(games);
        vm.setTotal(games.size());
        return vm;
    }

    @Transactional(readOnly = true)
    public List<Long> findFavoriteIds(long userId) {
        @SuppressWarnings("unchecked")
        List<Object> rows = em.createNativeQuery("""
                SELECT uf.game_id
                FROM game.user_favorites uf
                JOIN game.games g ON g.id = uf.game_id
                WHERE uf.user_id = ?
                  AND g.status = N'ACTIVE'
                ORDER BY uf.created_at DESC
                """)
                .setParameter(1, userId)
                .getResultList();

        List<Long> ids = new ArrayList<>();

        for (Object row : rows) {
            ids.add(toLong(row));
        }

        return ids;
    }

    @Transactional(readOnly = true)
    public List<FavoriteGameVm> findFavorites(long userId, int limit) {
        String sql = """
                SELECT
                    g.id,
                    g.code,
                    g.name,
                    g.status,
                    c.code AS category_code,
                    c.name AS category_name,
                    p.code AS provider_code,
                    p.name AS provider_name,
                    g.min_bet,
                    g.max_bet,
                    g.has_demo,
                    COALESCE(NULLIF(NULLIF(g.thumbnail_url, N''), N'noimage.png'), a.url, N'/client/img/games/default.jpg') AS thumbnail_url,
                    COALESCE(NULLIF(NULLIF(g.banner_url, N''), N'noimage.png'), ba.url, N'/client/img/banner/default.jpg') AS banner_url,
                    uf.created_at
                FROM game.user_favorites uf
                JOIN game.games g ON g.id = uf.game_id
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
                WHERE uf.user_id = ?
                  AND g.status = N'ACTIVE'
                ORDER BY uf.created_at DESC, g.id DESC
                """;

        try {
            return mapFavorites(
                    em.createNativeQuery(sql)
                            .setParameter(1, userId)
                            .setMaxResults(Math.max(1, limit))
                            .getResultList()
            );
        } catch (Exception ex) {
            String fallback = """
                    SELECT
                        g.id,
                        g.code,
                        g.name,
                        g.status,
                        c.code AS category_code,
                        c.name AS category_name,
                        p.code AS provider_code,
                        p.name AS provider_name,
                        g.min_bet,
                        g.max_bet,
                        CAST(1 AS bit) AS has_demo,
                        COALESCE(NULLIF(a.url, N'noimage.png'), N'/client/img/games/default.jpg') AS thumbnail_url,
                        COALESCE(NULLIF(ba.url, N'noimage.png'), N'/client/img/banner/default.jpg') AS banner_url,
                        uf.created_at
                    FROM game.user_favorites uf
                    JOIN game.games g ON g.id = uf.game_id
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
                    WHERE uf.user_id = ?
                      AND g.status = N'ACTIVE'
                    ORDER BY uf.created_at DESC, g.id DESC
                    """;

            return mapFavorites(
                    em.createNativeQuery(fallback)
                            .setParameter(1, userId)
                            .setMaxResults(Math.max(1, limit))
                            .getResultList()
            );
        }
    }

    @Transactional
    public synchronized ToggleResult toggle(long userId, long gameId) {
        ensureActiveGame(gameId);

        Object exists = em.createNativeQuery("""
                SELECT COUNT(1)
                FROM game.user_favorites WITH (UPDLOCK, HOLDLOCK)
                WHERE user_id = ?
                  AND game_id = ?
                """)
                .setParameter(1, userId)
                .setParameter(2, gameId)
                .getSingleResult();

        if (toLong(exists) > 0) {
            em.createNativeQuery("""
                    DELETE FROM game.user_favorites
                    WHERE user_id = ?
                      AND game_id = ?
                    """)
                    .setParameter(1, userId)
                    .setParameter(2, gameId)
                    .executeUpdate();

            return new ToggleResult(false, countFavorites(userId));
        }

        em.createNativeQuery("""
                INSERT INTO game.user_favorites(user_id, game_id, created_at)
                VALUES (?, ?, SYSUTCDATETIME())
                """)
                .setParameter(1, userId)
                .setParameter(2, gameId)
                .executeUpdate();

        return new ToggleResult(true, countFavorites(userId));
    }

    @Transactional(readOnly = true)
    public boolean isFavorited(long userId, long gameId) {
        Object value = em.createNativeQuery("""
                SELECT COUNT(1)
                FROM game.user_favorites
                WHERE user_id = ?
                  AND game_id = ?
                """)
                .setParameter(1, userId)
                .setParameter(2, gameId)
                .getSingleResult();

        return toLong(value) > 0;
    }

    @Transactional(readOnly = true)
    public long countFavorites(long userId) {
        Object value = em.createNativeQuery("""
                SELECT COUNT(1)
                FROM game.user_favorites uf
                JOIN game.games g ON g.id = uf.game_id
                WHERE uf.user_id = ?
                  AND g.status = N'ACTIVE'
                """)
                .setParameter(1, userId)
                .getSingleResult();

        return toLong(value);
    }

    private void ensureActiveGame(long gameId) {
        Object value;

        try {
            value = em.createNativeQuery("""
                    SELECT COUNT(1)
                    FROM game.games
                    WHERE id = ?
                      AND status = N'ACTIVE'
                    """)
                    .setParameter(1, gameId)
                    .getSingleResult();
        } catch (NoResultException ex) {
            value = 0;
        }

        if (toLong(value) <= 0) {
            throw new IllegalArgumentException("The game does not exist or is currently unavailable.");
        }
    }

    private List<FavoriteGameVm> mapFavorites(List<?> rows) {
        List<FavoriteGameVm> out = new ArrayList<>();

        for (Object row : rows) {
            Object[] r = (Object[]) row;

            FavoriteGameVm g = new FavoriteGameVm();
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
            g.setFavoritedAt(toLdt(r[13]));

            out.add(g);
        }

        return out;
    }

    private static Boolean toBool(Object value) {
        if (value == null) {
            return Boolean.FALSE;
        }
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value instanceof Number number) {
            return number.intValue() != 0;
        }
        String text = String.valueOf(value).trim();
        return "1".equals(text) || "true".equalsIgnoreCase(text) || "yes".equalsIgnoreCase(text);
    }

    private static String toStr(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static Long toLong(Object value) {
        if (value == null) {
            return 0L;
        }

        if (value instanceof Number number) {
            return number.longValue();
        }

        try {
            return Long.parseLong(String.valueOf(value));
        } catch (Exception ex) {
            return 0L;
        }
    }

    private static LocalDateTime toLdt(Object value) {
        if (value == null) {
            return null;
        }

        if (value instanceof LocalDateTime localDateTime) {
            return localDateTime;
        }

        if (value instanceof Timestamp timestamp) {
            return timestamp.toLocalDateTime();
        }

        if (value instanceof java.util.Date date) {
            return new Timestamp(date.getTime()).toLocalDateTime();
        }

        return null;
    }

    public record ToggleResult(boolean favorited, long total) {
    }
}