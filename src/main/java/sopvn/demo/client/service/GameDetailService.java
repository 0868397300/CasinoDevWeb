package sopvn.demo.client.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.client.viewmodel.FavoriteGameVm;
import sopvn.demo.client.viewmodel.GameDetailVm;

import java.util.ArrayList;
import java.util.List;

@Service
public class GameDetailService {

    @PersistenceContext(unitName = "core")
    private EntityManager em;

    private final UserFavoriteGameService userFavoriteGameService;

    public GameDetailService(UserFavoriteGameService userFavoriteGameService) {
        this.userFavoriteGameService = userFavoriteGameService;
    }

    @Transactional(readOnly = true)
    public GameDetailVm getGameDetail(String code, Long userId) {
        String sql = """
                SELECT
                    g.id,
                    g.code,
                    g.name,
                    g.status,
                    g.min_bet,
                    g.max_bet,
                    g.has_demo,
                    g.thumbnail_url,
                    g.banner_url,
                    c.code AS category_code,
                    c.name AS category_name,
                    c.icon_url AS category_icon,
                    c.banner_url AS category_banner,
                    p.code AS provider_code,
                    p.name AS provider_name,
                    p.logo_url AS provider_logo,
                    p.banner_url AS provider_banner,
                    g.category_id
                FROM game.games g
                JOIN game.game_categories c ON c.id = g.category_id
                JOIN game.game_providers p ON p.id = g.provider_id
                WHERE g.code = ? AND g.status = N'ACTIVE'
                """;

        try {
            Object[] r = (Object[]) em.createNativeQuery(sql)
                    .setParameter(1, code)
                    .getSingleResult();

            GameDetailVm vm = new GameDetailVm();
            vm.setId(toLong(r[0]));
            vm.setCode(toStr(r[1]));
            vm.setName(toStr(r[2]));
            vm.setStatus(toStr(r[3]));
            vm.setMinBet(toLong(r[4]));
            vm.setMaxBet(toLong(r[5]));
            vm.setHasDemo(toBool(r[6]));
            vm.setThumbnailUrl(toStr(r[7]));
            vm.setBannerUrl(toStr(r[8]));
            vm.setCategoryCode(toStr(r[9]));
            vm.setCategoryName(toStr(r[10]));
            vm.setCategoryIconUrl(toStr(r[11]));
            vm.setCategoryBannerUrl(toStr(r[12]));
            vm.setProviderCode(toStr(r[13]));
            vm.setProviderName(toStr(r[14]));
            vm.setProviderLogoUrl(toStr(r[15]));
            vm.setProviderBannerUrl(toStr(r[16]));

            long categoryId = toLong(r[17]);

            // Set favorite status
            if (userId != null) {
                vm.setIsFavorited(userFavoriteGameService.isFavorited(userId, vm.getId()));
            } else {
                vm.setIsFavorited(false);
            }

            // Fetch screenshots
            vm.setScreenshots(findScreenshots(vm.getId()));

            // Fetch related games
            vm.setRelatedGames(findRelatedGames(categoryId, vm.getId()));

            return vm;

        } catch (NoResultException ex) {
            return null;
        }
    }

    @Transactional(readOnly = true)
    public List<String> findScreenshots(long gameId) {
        @SuppressWarnings("unchecked")
        List<Object> rows = em.createNativeQuery("""
                SELECT url
                FROM game.game_assets
                WHERE game_id = ? AND type = N'SCREENSHOT'
                ORDER BY sort_order ASC, id ASC
                """)
                .setParameter(1, gameId)
                .getResultList();

        List<String> list = new ArrayList<>();
        for (Object row : rows) {
            list.add(toStr(row));
        }
        return list;
    }

    @Transactional(readOnly = true)
    public List<FavoriteGameVm> findRelatedGames(long categoryId, long gameId) {
        String sql = """
                SELECT TOP 4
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
                    COALESCE(NULLIF(NULLIF(g.banner_url, N''), N'noimage.png'), ba.url, N'/client/img/banner/default.jpg') AS banner_url
                FROM game.games g
                JOIN game.game_categories c ON c.id = g.category_id
                JOIN game.game_providers p ON p.id = g.provider_id
                OUTER APPLY (
                    SELECT TOP 1 url FROM game.game_assets WHERE game_id = g.id AND type = N'THUMBNAIL' ORDER BY sort_order ASC, id ASC
                ) a
                OUTER APPLY (
                    SELECT TOP 1 url FROM game.game_assets WHERE game_id = g.id AND type = N'BANNER' ORDER BY sort_order ASC, id ASC
                ) ba
                WHERE g.category_id = ? AND g.id <> ? AND g.status = N'ACTIVE'
                ORDER BY g.id DESC
                """;

        @SuppressWarnings("unchecked")
        List<Object[]> rows = em.createNativeQuery(sql)
                .setParameter(1, categoryId)
                .setParameter(2, gameId)
                .getResultList();

        List<FavoriteGameVm> out = new ArrayList<>();
        for (Object[] r : rows) {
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
}
