package sopvn.demo.client.controller;

import org.springframework.stereotype.Controller;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.ui.Model;
import jakarta.servlet.http.HttpSession;
import sopvn.demo.auth.session.AuthSession;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import sopvn.demo.core.dto.GameCardDto;
import sopvn.demo.core.dto.GameTagFilterDto;
import sopvn.demo.core.service.GameTagFilterService;
import sopvn.demo.core.service.HomeService;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.dao.EmptyResultDataAccessException;

@Controller
public class HomeController {

    private final HomeService homeService;
    private final JdbcTemplate jdbc;
    private final GameTagFilterService gameTagFilterService;

    public HomeController(HomeService homeService,
                          JdbcTemplate jdbc,
                          GameTagFilterService gameTagFilterService) {
        this.homeService = homeService;
        this.jdbc = jdbc;
        this.gameTagFilterService = gameTagFilterService;
    }

    @GetMapping("/")
    public String home(Model model, HttpSession session) {
        model.addAttribute("pageTitle", "GamingHub - Trang chủ");
        model.addAttribute("vm", homeService.buildHomeVm(AuthSession.getUserId(session)));

        // IMPORTANT: dynamic fragment insertion must pass template and fragment separately
        model.addAttribute("contentTemplate", "client/pages/home");
        model.addAttribute("contentFragment", "content");

        return "client/layout";
    }


    @GetMapping("/providers/{providerId}")
    public String providerLanding(@PathVariable("providerId") Long providerId,
                                  Model model) {
        return lobbyPage(providerId, null, model);
    }

    @GetMapping("/categories/{categoryId}")
    public String categoryLanding(@PathVariable("categoryId") Long categoryId,
                                  Model model) {
        var category = findCategory(categoryId);
        var lobbies = findCategoryLobbies(categoryId);
        var games = prepareGames(queryCategoryGames(categoryId));
        String categoryName = String.valueOf(category.getOrDefault("name", "Danh mục"));

        model.addAttribute("pageTitle", categoryName + " - GamingHub");
        model.addAttribute("vm", homeService.buildHomeVm());
        model.addAttribute("category", category);
        model.addAttribute("lobbies", lobbies);
        model.addAttribute("games", games);
        model.addAttribute("gameTags", gameTagFilterService.buildAvailableFilters(games));
        model.addAttribute("gameCount", games == null ? 0 : games.size());
        model.addAttribute("lobbyCount", lobbies == null ? 0 : lobbies.size());
        model.addAttribute("categoryName", categoryName);
        model.addAttribute("contentTemplate", "client/pages/category-landing");
        model.addAttribute("contentFragment", "content");
        return "client/layout";
    }

    @GetMapping("/lobbies/{providerId}/games")
    public String lobbyPage(@PathVariable("providerId") Long providerId,
                            @RequestParam(value = "categoryId", required = false) Long categoryId,
                            Model model) {
        var provider = findProvider(providerId);
        var category = categoryId != null ? findCategory(categoryId) : Map.<String, Object>of();
        var games = loadLobbyGamesSafe(providerId, categoryId);

        String providerName = String.valueOf(provider.getOrDefault("name", "Sảnh game"));
        String categoryName = String.valueOf(category.getOrDefault("name", "Tất cả danh mục"));

        model.addAttribute("pageTitle", providerName + " - GamingHub");
        model.addAttribute("vm", homeService.buildHomeVm());
        model.addAttribute("provider", provider);
        model.addAttribute("category", category);
        model.addAttribute("categoryId", categoryId);
        model.addAttribute("providerCategories", findProviderCategories(providerId));
        model.addAttribute("games", games);
        model.addAttribute("gameTags", gameTagFilterService.buildAvailableFilters(games));
        model.addAttribute("gameCount", games == null ? 0 : games.size());
        model.addAttribute("providerName", providerName);
        model.addAttribute("categoryName", categoryName);
        model.addAttribute("contentTemplate", "client/pages/lobby-games");
        model.addAttribute("contentFragment", "content");
        return "client/layout";
    }

    @GetMapping("/api/lobbies/{providerId}/games")
    @ResponseBody
    public List<GameCardDto> lobbyGames(@PathVariable("providerId") Long providerId,
                                        @RequestParam(value = "categoryId", required = false) Long categoryId) {
        return loadLobbyGamesSafe(providerId, categoryId);
    }

    @GetMapping("/api/lobbies/{providerId}/games/direct")
    @ResponseBody
    public List<GameCardDto> lobbyGamesDirect(@PathVariable("providerId") Long providerId,
                                              @RequestParam(value = "categoryId", required = false) Long categoryId) {
        return loadLobbyGamesSafe(providerId, categoryId);
    }

    @GetMapping("/api/game-tags")
    @ResponseBody
    public List<GameTagFilterDto> activeGameTags() {
        return gameTagFilterService.findActiveTags();
    }

    /**
     * Extremely defensive lobby loader for the client modal.
     *
     * Why this exists:
     * - The lobby modal must never hang on heavy joins or old provider/category data.
     * - If provider + category returns no data, we fall back to provider only.
     * - If provider only still returns no data, we fall back to the provider's category.
     * - If even that fails, we return latest active games so the modal always renders something useful.
     */
    private List<GameCardDto> loadLobbyGamesSafe(Long providerId, Long categoryId) {
        if (providerId == null || providerId <= 0) {
            return List.of();
        }

        List<GameCardDto> result;

        result = queryLobbyGames("PROVIDER_AND_CATEGORY", providerId, categoryId);
        if (!result.isEmpty()) return prepareGames(result);

        result = queryLobbyGames("PROVIDER_ONLY", providerId, null);
        if (!result.isEmpty()) return prepareGames(result);

        result = queryLobbyGames("PROVIDER_CATEGORY", providerId, categoryId);
        if (!result.isEmpty()) return prepareGames(result);

        result = queryLobbyGames("LATEST_ACTIVE", providerId, categoryId);
        if (!result.isEmpty()) return prepareGames(result);

        try {
            return prepareGames(homeService.findLobbyGames(categoryId, providerId));
        } catch (Exception ignored) {
            return List.of();
        }
    }



    private List<GameCardDto> prepareGames(List<GameCardDto> games) {
        return gameTagFilterService.enrichGames(ensureLaunchUrls(games));
    }

    private List<GameCardDto> ensureLaunchUrls(List<GameCardDto> games) {
        if (games == null || games.isEmpty()) {
            return List.of();
        }
        for (GameCardDto g : games) {
            if (g == null) {
                continue;
            }
            if (g.getLaunchUrl() == null || g.getLaunchUrl().isBlank() || "/".equals(g.getLaunchUrl())) {
                g.setLaunchUrl(resolveLaunchUrl(g.getCode()));
            }
        }
        return games;
    }

    private Map<String, Object> findProvider(Long providerId) {
        Map<String, Object> fallback = Map.of(
                "id", providerId == null ? 0L : providerId,
                "name", "Sảnh game",
                "code", "LOBBY",
                "logo_url", "/client/img/placeholder-provider.svg",
                "banner_url", "/client/img/providers/internal-banner.jpg"
        );
        if (providerId == null) return normalizeProviderAssets(fallback);
        try {
            return normalizeProviderAssets(jdbc.queryForMap("""
                SELECT id, category_id, code, name, logo_url, banner_url
                FROM game.game_providers
                WHERE id = ?
            """, providerId));
        } catch (EmptyResultDataAccessException ex) {
            return normalizeProviderAssets(fallback);
        } catch (Exception ex) {
            try {
                return normalizeProviderAssets(jdbc.queryForMap("""
                    SELECT id, category_id, code, name, logo_url
                    FROM game.game_providers
                    WHERE id = ?
                """, providerId));
            } catch (Exception ignored) {
                return normalizeProviderAssets(fallback);
            }
        }
    }

    private Map<String, Object> findCategory(Long categoryId) {
        Map<String, Object> fallback = Map.of(
                "id", categoryId == null ? 0L : categoryId,
                "name", categoryId == null ? "Tất cả danh mục" : "Danh mục",
                "code", categoryId == null ? "ALL" : "CATEGORY",
                "icon_url", "/client/img/categories/default.png",
                "banner_url", "/client/img/banner/default.jpg"
        );
        if (categoryId == null) return normalizeCategoryAssets(fallback);
        try {
            return normalizeCategoryAssets(jdbc.queryForMap("""
                SELECT id, code, name, icon_url, banner_url, display_order
                FROM game.game_categories
                WHERE id = ?
            """, categoryId));
        } catch (EmptyResultDataAccessException ex) {
            return normalizeCategoryAssets(fallback);
        } catch (Exception ex) {
            try {
                return normalizeCategoryAssets(jdbc.queryForMap("""
                    SELECT id, code, name, display_order
                    FROM game.game_categories
                    WHERE id = ?
                """, categoryId));
            } catch (Exception ignored) {
                return normalizeCategoryAssets(fallback);
            }
        }
    }

    private List<Map<String, Object>> findCategoryLobbies(Long categoryId) {
        if (categoryId == null || categoryId <= 0) return List.of();
        try {
            return normalizeLobbyAssets(jdbc.queryForList("""
                SELECT TOP 80
                    p.id, p.code, p.name, p.logo_url, p.banner_url, COUNT(1) AS game_count
                FROM game.games g
                JOIN game.game_providers p ON p.id = g.provider_id
                WHERE g.category_id = ?
                  AND g.status = N'ACTIVE'
                  AND p.is_active = 1
                GROUP BY p.id, p.code, p.name, p.logo_url, p.banner_url
                ORDER BY COUNT(1) DESC, p.name ASC
            """, categoryId));
        } catch (Exception ex) {
            try {
                return normalizeLobbyAssets(jdbc.queryForList("""
                    SELECT TOP 80
                        p.id, p.code, p.name, p.logo_url, COUNT(1) AS game_count
                    FROM game.games g
                    JOIN game.game_providers p ON p.id = g.provider_id
                    WHERE g.category_id = ?
                      AND g.status = N'ACTIVE'
                      AND p.is_active = 1
                    GROUP BY p.id, p.code, p.name, p.logo_url
                    ORDER BY COUNT(1) DESC, p.name ASC
                """, categoryId));
            } catch (Exception ignored) {
                return List.of();
            }
        }
    }

    private Map<String, Object> normalizeProviderAssets(Map<String, Object> source) {
        Map<String, Object> result = new LinkedHashMap<>(source == null ? Map.of() : source);
        result.put("logo_url", normalizeAssetPath(
                result.get("logo_url"),
                "/uploads/logos/",
                "/client/img/placeholder-provider.svg"
        ));
        result.put("banner_url", normalizeAssetPath(
                result.get("banner_url"),
                "/uploads/banners/",
                "/client/img/providers/internal-banner.jpg"
        ));
        return result;
    }

    private Map<String, Object> normalizeCategoryAssets(Map<String, Object> source) {
        Map<String, Object> result = new LinkedHashMap<>(source == null ? Map.of() : source);
        result.put("icon_url", normalizeAssetPath(
                result.get("icon_url"),
                "/uploads/icons/",
                "/client/img/categories/default.png"
        ));
        result.put("banner_url", normalizeAssetPath(
                result.get("banner_url"),
                "/uploads/banners/",
                "/client/img/banner/default.jpg"
        ));
        return result;
    }

    private List<Map<String, Object>> normalizeLobbyAssets(List<Map<String, Object>> rows) {
        if (rows == null || rows.isEmpty()) return List.of();
        List<Map<String, Object>> result = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            result.add(normalizeProviderAssets(row));
        }
        return result;
    }

    private String normalizeAssetPath(Object rawValue, String uploadPrefix, String fallback) {
        if (rawValue == null) return fallback;
        String value = String.valueOf(rawValue).trim().replace('\\', '/');
        if (value.isEmpty() || "noimage.png".equalsIgnoreCase(value)) return fallback;
        if (value.startsWith("http://") || value.startsWith("https://") || value.startsWith("data:")) {
            return value;
        }
        if (value.startsWith("/")) return value;
        if (value.startsWith("uploads/") || value.startsWith("client/")) return "/" + value;
        if (value.contains("/")) return "/" + value;
        return uploadPrefix + value;
    }

    private List<Map<String, Object>> findProviderCategories(Long providerId) {
        if (providerId == null || providerId <= 0) return List.of();
        try {
            return jdbc.queryForList("""
                SELECT
                    c.id, c.code, c.name, c.icon_url, c.banner_url, COUNT(1) AS game_count
                FROM game.games g
                JOIN game.game_categories c ON c.id = g.category_id
                WHERE g.provider_id = ?
                  AND g.status = N'ACTIVE'
                  AND c.is_active = 1
                GROUP BY c.id, c.code, c.name, c.icon_url, c.banner_url, c.display_order
                ORDER BY c.display_order ASC, c.id ASC
            """, providerId);
        } catch (Exception ex) {
            try {
                return jdbc.queryForList("""
                    SELECT
                        c.id, c.code, c.name, COUNT(1) AS game_count
                    FROM game.games g
                    JOIN game.game_categories c ON c.id = g.category_id
                    WHERE g.provider_id = ?
                      AND g.status = N'ACTIVE'
                      AND c.is_active = 1
                    GROUP BY c.id, c.code, c.name, c.display_order
                    ORDER BY c.display_order ASC, c.id ASC
                """, providerId);
            } catch (Exception ignored) {
                return List.of();
            }
        }
    }

    private List<GameCardDto> queryCategoryGames(Long categoryId) {
        if (categoryId == null || categoryId <= 0) return List.of();
        String sql = """
            SELECT TOP 240
                g.id,
                g.code,
                g.name,
                g.status,
                ISNULL(c.code, N'OTHER') AS category_code,
                ISNULL(c.name, N'Khác') AS category_name,
                ISNULL(p.code, N'INTERNAL') AS provider_code,
                ISNULL(p.name, N'GamingHub') AS provider_name,
                g.min_bet,
                g.max_bet,
                g.has_demo,
                COALESCE(NULLIF(NULLIF(g.thumbnail_url, N''), N'noimage.png'), a.url, N'/client/img/games/default.jpg') AS thumbnail_url,
                COALESCE(NULLIF(NULLIF(g.banner_url, N''), N'noimage.png'), ba.url, N'/client/img/banner/default.jpg') AS banner_url
            FROM game.games g
            LEFT JOIN game.game_categories c ON c.id = g.category_id
            LEFT JOIN game.game_providers p ON p.id = g.provider_id
            OUTER APPLY (
                SELECT TOP 1 ga.url
                FROM game.game_assets ga
                WHERE ga.game_id = g.id AND ga.type = N'THUMBNAIL'
                ORDER BY ga.sort_order ASC, ga.id ASC
            ) a
            OUTER APPLY (
                SELECT TOP 1 gba.url
                FROM game.game_assets gba
                WHERE gba.game_id = g.id AND gba.type = N'BANNER'
                ORDER BY gba.sort_order ASC, gba.id ASC
            ) ba
            WHERE g.status = N'ACTIVE'
              AND g.category_id = ?
            ORDER BY g.id DESC
        """;
        try {
            return jdbc.query(sql, new Object[]{categoryId}, (rs, rowNum) -> {
                GameCardDto g = new GameCardDto();
                g.setId(rs.getLong("id"));
                String code = rs.getString("code");
                g.setCode(code);
                g.setLaunchUrl(resolveLaunchUrl(code));
                g.setName(rs.getString("name"));
                g.setStatus(rs.getString("status"));
                g.setCategoryCode(rs.getString("category_code"));
                g.setCategoryName(rs.getString("category_name"));
                g.setProviderCode(rs.getString("provider_code"));
                g.setProviderName(rs.getString("provider_name"));
                long minBet = rs.getLong("min_bet");
                if (!rs.wasNull()) g.setMinBet(minBet);
                long maxBet = rs.getLong("max_bet");
                if (!rs.wasNull()) g.setMaxBet(maxBet);
                boolean hasDemo = rs.getBoolean("has_demo");
                if (!rs.wasNull()) g.setHasDemo(hasDemo);
                g.setThumbnailUrl(rs.getString("thumbnail_url"));
                g.setBannerUrl(rs.getString("banner_url"));
                return g;
            });
        } catch (Exception ex) {
            return List.of();
        }
    }

    private List<GameCardDto> queryLobbyGames(String mode, Long providerId, Long categoryId) {
        String where;
        Object[] args;

        switch (mode) {
            case "PROVIDER_AND_CATEGORY" -> {
                if (categoryId == null || categoryId <= 0) {
                    return queryLobbyGames("PROVIDER_ONLY", providerId, null);
                }
                where = "g.provider_id = ? AND g.category_id = ?";
                args = new Object[]{providerId, categoryId};
            }
            case "PROVIDER_ONLY" -> {
                where = "g.provider_id = ?";
                args = new Object[]{providerId};
            }
            case "PROVIDER_CATEGORY" -> {
                where = "g.category_id = (SELECT TOP 1 category_id FROM game.game_providers WHERE id = ?)";
                args = new Object[]{providerId};
            }
            default -> {
                where = "1 = 1";
                args = new Object[]{};
            }
        }

        String sql = """
            SELECT TOP 120
                g.id,
                g.code,
                g.name,
                g.status,
                ISNULL(c.code, N'OTHER') AS category_code,
                ISNULL(c.name, N'Khác') AS category_name,
                ISNULL(p.code, N'INTERNAL') AS provider_code,
                ISNULL(p.name, N'GamingHub') AS provider_name,
                g.min_bet,
                g.max_bet,
                g.has_demo,
                COALESCE(NULLIF(NULLIF(g.thumbnail_url, N''), N'noimage.png'), a.url, N'/client/img/games/default.jpg') AS thumbnail_url,
                COALESCE(NULLIF(NULLIF(g.banner_url, N''), N'noimage.png'), ba.url, N'/client/img/banner/default.jpg') AS banner_url
            FROM game.games g
            LEFT JOIN game.game_categories c ON c.id = g.category_id
            LEFT JOIN game.game_providers p ON p.id = g.provider_id
            OUTER APPLY (
                SELECT TOP 1 ga.url
                FROM game.game_assets ga
                WHERE ga.game_id = g.id AND ga.type = N'THUMBNAIL'
                ORDER BY ga.sort_order ASC, ga.id ASC
            ) a
            OUTER APPLY (
                SELECT TOP 1 gba.url
                FROM game.game_assets gba
                WHERE gba.game_id = g.id AND gba.type = N'BANNER'
                ORDER BY gba.sort_order ASC, gba.id ASC
            ) ba
            WHERE g.status = N'ACTIVE'
              AND """ + where + """
            ORDER BY g.id DESC
        """;

        try {
            return jdbc.query(sql, args, (rs, rowNum) -> {
                GameCardDto g = new GameCardDto();
                g.setId(rs.getLong("id"));
                String code = rs.getString("code");
                g.setCode(code);
                g.setLaunchUrl(resolveLaunchUrl(code));
                g.setName(rs.getString("name"));
                g.setStatus(rs.getString("status"));
                g.setCategoryCode(rs.getString("category_code"));
                g.setCategoryName(rs.getString("category_name"));
                g.setProviderCode(rs.getString("provider_code"));
                g.setProviderName(rs.getString("provider_name"));
                long minBet = rs.getLong("min_bet");
                if (!rs.wasNull()) g.setMinBet(minBet);
                long maxBet = rs.getLong("max_bet");
                if (!rs.wasNull()) g.setMaxBet(maxBet);
                boolean hasDemo = rs.getBoolean("has_demo");
                if (!rs.wasNull()) g.setHasDemo(hasDemo);
                g.setThumbnailUrl(rs.getString("thumbnail_url"));
                g.setBannerUrl(rs.getString("banner_url"));
                return g;
            });
        } catch (Exception ignored) {
            return List.of();
        }
    }


    private String resolveLaunchUrl(String code) {
        if (code == null || code.isBlank()) {
            return "/";
        }
        return switch (code) {
            case "HILO_DT_01" -> "/gamedt/hilo";
            case "PLINKO_DT_01" -> "/gamedt/plinko";
            case "MINES_DT_01" -> "/gamedt/mines";
            case "JEWEL_DT_01" -> "/gamedt/jewel";
            default -> "/games/" + code + "/play";
        };
    }

}
