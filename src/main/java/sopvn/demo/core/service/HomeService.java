package sopvn.demo.core.service;

import org.springframework.stereotype.Service;
import sopvn.demo.core.dto.CategorySectionDto;
import sopvn.demo.core.dto.NavCategoryDto;
import sopvn.demo.core.dto.ProviderLobbyDto;
import sopvn.demo.core.dto.GameCardDto;
import sopvn.demo.core.dto.HomePageVm;
import sopvn.demo.core.repository.HomeRepository;
import sopvn.demo.client.repository.UserRecentGameRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
public class HomeService {

    private final HomeRepository repo;
    private final UserRecentGameRepository recentGameRepository;
    private final GameTagFilterService gameTagFilterService;

    public HomeService(HomeRepository repo,
                       UserRecentGameRepository recentGameRepository,
                       GameTagFilterService gameTagFilterService) {
        this.repo = repo;
        this.recentGameRepository = recentGameRepository;
        this.gameTagFilterService = gameTagFilterService;
    }


    public List<GameCardDto> findLobbyGames(Long categoryId, Long providerId) {
        if (providerId == null || providerId <= 0) {
            return Collections.emptyList();
        }
        try {
            return gameTagFilterService.enrichGames(repo.findGamesByCategoryAndProvider(categoryId, providerId, 240));
        } catch (Exception ex) {
            return Collections.emptyList();
        }
    }

    public HomePageVm buildHomeVm() {
        return buildHomeVm(null);
    }

    public HomePageVm buildHomeVm(Long userId) {
        HomePageVm vm = new HomePageVm();
        vm.setRecentGames(gameTagFilterService.enrichGames(userId == null ? Collections.emptyList() : recentGameRepository.findLatest(userId, 8)));
        vm.setKpi(repo.loadKpi());
        var categories = repo.findActiveCategories();
        normalizeCategoryAssets(categories);
        vm.setCategories(categories);

        // Header mega-menu: category -> provider lobbies
        List<NavCategoryDto> nav = new ArrayList<>();
        if (categories != null) {
            for (var c : categories) {
                NavCategoryDto n = new NavCategoryDto();
                n.setCategory(c);
                try {
                    var lobbies = repo.findLobbiesByCategoryId(c.getId(), 8);
                    normalizeLobbyAssets(lobbies);
                    attachLobbyGamesJson(lobbies, c.getId());
                    n.setLobbies(lobbies);
                } catch (Exception ex) {
                    // If DB chưa có cột/logo_url, vẫn cho hệ thống chạy với menu rỗng.
                    n.setLobbies(Collections.emptyList());
                }
                nav.add(n);
            }
        }
        vm.setNavCategories(nav);

        // Home main sections per category (similar concept to casino sites: category -> lobbies + featured games)
        List<CategorySectionDto> sections = new ArrayList<>();
        if (categories != null) {
            for (var c : categories) {
                CategorySectionDto s = new CategorySectionDto();
                s.setCategory(c);

                // lobbies (providers)
                try {
                    var lobbies = repo.findLobbiesByCategoryId(c.getId(), 10);
                    normalizeLobbyAssets(lobbies);
                    attachLobbyGamesJson(lobbies, c.getId());
                    s.setLobbies(lobbies);
                } catch (Exception ex) {
                    s.setLobbies(Collections.emptyList());
                }

                // featured games
                try {
                    s.setGames(gameTagFilterService.enrichGames(repo.findGamesByCategoryId(c.getId(), 8)));
                } catch (Exception ex) {
                    s.setGames(Collections.emptyList());
                }

                sections.add(s);
            }
        }
        vm.setSections(sections);

        var hot = repo.findHotGamesByStakeLast7Days(12);
        if (hot == null || hot.isEmpty()) {
            hot = repo.findNewGames(12);
        }
        vm.setHotGames(gameTagFilterService.enrichGames(hot));

        vm.setNewGames(gameTagFilterService.enrichGames(repo.findNewGames(12)));

        // Thanh lọc tag ngay trên trang chủ (Tất cả / HOT / NEW / JACKPOT...).
        // Lấy tối đa 24 game để giao diện gọn, đủ dữ liệu kiểm tra và không tải nặng.
        var tagGames = gameTagFilterService.enrichGames(repo.findNewGames(24));
        vm.setTagGames(tagGames);
        vm.setGameTags(gameTagFilterService.buildAllActiveFilters(tagGames));

        // Jackpot section should show ALL games in Slots (Nổ hũ) category.
        // Not just top pools (which would hide games without a pool row).
        // Category code in DB: SLOTS.
        vm.setJackpots(repo.findJackpotsByCategoryCode("SLOTS", 200));

        // total jackpot for the main card
        long total = 0L;
        if (vm.getJackpots() != null) {
            for (var j : vm.getJackpots()) {
                if (j != null && j.getPoolBalance() != null) {
                    total += j.getPoolBalance();
                }
            }
        }
        vm.setTotalJackpot(total);

        try {
            vm.setPromotions(repo.findActivePromotions(8));
        } catch (Exception ex) {
            vm.setPromotions(Collections.emptyList());
        }

        return vm;
    }

    private void attachLobbyGamesJson(List<ProviderLobbyDto> lobbies, Long categoryId) {
        if (lobbies == null || lobbies.isEmpty()) return;
        for (ProviderLobbyDto lobby : lobbies) {
            if (lobby == null || lobby.getId() == null) continue;
            try {
                List<GameCardDto> games = repo.findGamesByCategoryAndProvider(categoryId, lobby.getId(), 120);
                if (games == null || games.isEmpty()) {
                    games = repo.findGamesByCategoryId(categoryId, 120);
                }
                lobby.setGamesJson(toGamesJson(gameTagFilterService.enrichGames(games)));
            } catch (Exception ex) {
                lobby.setGamesJson("[]");
            }
        }
    }

    private String toGamesJson(List<GameCardDto> games) {
        if (games == null || games.isEmpty()) return "[]";
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        for (GameCardDto g : games) {
            if (g == null) continue;
            if (!first) sb.append(',');
            first = false;
            sb.append('{')
              .append("\"id\":").append(g.getId() == null ? 0 : g.getId()).append(',')
              .append("\"code\":\"").append(jsonEscape(g.getCode())).append("\",")
              .append("\"name\":\"").append(jsonEscape(g.getName())).append("\",")
              .append("\"categoryCode\":\"").append(jsonEscape(g.getCategoryCode())).append("\",")
              .append("\"categoryName\":\"").append(jsonEscape(g.getCategoryName())).append("\",")
              .append("\"providerCode\":\"").append(jsonEscape(g.getProviderCode())).append("\",")
              .append("\"providerName\":\"").append(jsonEscape(g.getProviderName())).append("\",")
              .append("\"minBet\":").append(g.getMinBet() == null ? 0 : g.getMinBet()).append(',')
              .append("\"maxBet\":").append(g.getMaxBet() == null ? 0 : g.getMaxBet()).append(',')
              .append("\"hasDemo\":").append(Boolean.TRUE.equals(g.getHasDemo())).append(',')
              .append("\"thumbnailUrl\":\"").append(jsonEscape(g.getThumbnailUrl())).append("\",")
              .append("\"bannerUrl\":\"").append(jsonEscape(g.getBannerUrl())).append("\",")
              .append("\"status\":\"").append(jsonEscape(g.getStatus())).append("\",")
              .append("\"tagCodes\":\"").append(jsonEscape(g.getTagCodes())).append("\",")
              .append("\"tagNames\":\"").append(jsonEscape(g.getTagNames())).append("\",")
              .append("\"launchUrl\":\"").append(jsonEscape(g.getLaunchUrl())).append("\"")
              .append('}');
        }
        sb.append(']');
        return sb.toString();
    }

    private void normalizeCategoryAssets(List<sopvn.demo.core.dto.CategoryDto> categories) {
        if (categories == null || categories.isEmpty()) return;
        for (var category : categories) {
            if (category == null) continue;
            category.setIconUrl(normalizeAssetPath(
                    category.getIconUrl(),
                    "/uploads/icons/",
                    "/client/img/categories/default.png"
            ));
            category.setBannerUrl(normalizeAssetPath(
                    category.getBannerUrl(),
                    "/uploads/banners/",
                    "/client/img/banner/default.jpg"
            ));
        }
    }

    private void normalizeLobbyAssets(List<ProviderLobbyDto> lobbies) {
        if (lobbies == null || lobbies.isEmpty()) return;
        for (ProviderLobbyDto lobby : lobbies) {
            if (lobby == null) continue;
            lobby.setLogoUrl(normalizeAssetPath(
                    lobby.getLogoUrl(),
                    "/uploads/logos/",
                    "/client/img/placeholder-provider.svg"
            ));
            lobby.setBannerUrl(normalizeAssetPath(
                    lobby.getBannerUrl(),
                    "/uploads/banners/",
                    "/client/img/providers/internal-banner.jpg"
            ));
        }
    }

    private String normalizeAssetPath(String rawValue, String uploadPrefix, String fallback) {
        if (rawValue == null) return fallback;
        String value = rawValue.trim().replace('\\', '/');
        if (value.isEmpty() || "noimage.png".equalsIgnoreCase(value)) return fallback;
        if (value.startsWith("http://") || value.startsWith("https://") || value.startsWith("data:")) {
            return value;
        }
        if (value.startsWith("/")) return value;
        if (value.startsWith("uploads/") || value.startsWith("client/")) return "/" + value;
        if (value.contains("/")) return "/" + value;
        return uploadPrefix + value;
    }

    private String jsonEscape(String v) {
        if (v == null) return "";
        StringBuilder out = new StringBuilder(v.length() + 16);
        for (int i = 0; i < v.length(); i++) {
            char c = v.charAt(i);
            switch (c) {
                case '\\' -> out.append("\\\\");
                case '"' -> out.append("\\\"");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> out.append(c);
            }
        }
        return out.toString();
    }

}
