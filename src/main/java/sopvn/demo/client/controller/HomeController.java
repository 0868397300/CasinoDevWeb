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
import sopvn.demo.core.service.HomeService;

import java.util.List;
import java.util.Map;
import org.springframework.dao.EmptyResultDataAccessException;

@Controller
public class HomeController {

    private final HomeService homeService;
    private final JdbcTemplate jdbc;

    public HomeController(HomeService homeService, JdbcTemplate jdbc) {
        this.homeService = homeService;
        this.jdbc = jdbc;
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
        model.addAttribute("games", games);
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
        if (!result.isEmpty()) return ensureLaunchUrls(result);

        result = queryLobbyGames("PROVIDER_ONLY", providerId, null);
        if (!result.isEmpty()) return ensureLaunchUrls(result);

        result = queryLobbyGames("PROVIDER_CATEGORY", providerId, categoryId);
        if (!result.isEmpty()) return ensureLaunchUrls(result);

        result = queryLobbyGames("LATEST_ACTIVE", providerId, categoryId);
        if (!result.isEmpty()) return ensureLaunchUrls(result);

        try {
            return ensureLaunchUrls(homeService.findLobbyGames(categoryId, providerId));
        } catch (Exception ignored) {
            return List.of();
        }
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
        if (providerId == null) return Map.of("id", 0L, "name", "Sảnh game", "code", "LOBBY", "logo_url", "/client/img/placeholder-provider.svg");
        try {
            return jdbc.queryForMap("""
                SELECT id, code, name, logo_url
                FROM game.game_providers
                WHERE id = ?
            """, providerId);
        } catch (EmptyResultDataAccessException ex) {
            return Map.of("id", providerId, "name", "Sảnh game", "code", "LOBBY", "logo_url", "/client/img/placeholder-provider.svg");
        } catch (Exception ex) {
            return Map.of("id", providerId, "name", "Sảnh game", "code", "LOBBY", "logo_url", "/client/img/placeholder-provider.svg");
        }
    }

    private Map<String, Object> findCategory(Long categoryId) {
        if (categoryId == null) return Map.of("id", 0L, "name", "Tất cả danh mục", "code", "ALL");
        try {
            return jdbc.queryForMap("""
                SELECT id, code, name
                FROM game.game_categories
                WHERE id = ?
            """, categoryId);
        } catch (EmptyResultDataAccessException ex) {
            return Map.of("id", categoryId, "name", "Danh mục", "code", "CATEGORY");
        } catch (Exception ex) {
            return Map.of("id", categoryId, "name", "Danh mục", "code", "CATEGORY");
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
                COALESCE(NULLIF(g.thumbnail_url, N''), a.url, N'/client/img/games/default.jpg') AS thumbnail_url
            FROM game.games g
            LEFT JOIN game.game_categories c ON c.id = g.category_id
            LEFT JOIN game.game_providers p ON p.id = g.provider_id
            OUTER APPLY (
                SELECT TOP 1 ga.url
                FROM game.game_assets ga
                WHERE ga.game_id = g.id AND ga.type = N'THUMBNAIL'
                ORDER BY ga.sort_order ASC, ga.id ASC
            ) a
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
                g.setThumbnailUrl(rs.getString("thumbnail_url"));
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
