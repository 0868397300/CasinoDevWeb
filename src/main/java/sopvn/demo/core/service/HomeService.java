package sopvn.demo.core.service;

import org.springframework.stereotype.Service;
import sopvn.demo.core.dto.CategorySectionDto;
import sopvn.demo.core.dto.NavCategoryDto;
import sopvn.demo.core.dto.GameCardDto;
import sopvn.demo.core.dto.HomePageVm;
import sopvn.demo.core.repository.HomeRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
public class HomeService {

    private final HomeRepository repo;

    public HomeService(HomeRepository repo) {
        this.repo = repo;
    }


    public List<GameCardDto> findLobbyGames(Long categoryId, Long providerId) {
        if (providerId == null || providerId <= 0) {
            return Collections.emptyList();
        }
        try {
            return repo.findGamesByCategoryAndProvider(categoryId, providerId, 240);
        } catch (Exception ex) {
            return Collections.emptyList();
        }
    }

    public HomePageVm buildHomeVm() {
        HomePageVm vm = new HomePageVm();
        vm.setKpi(repo.loadKpi());
        var categories = repo.findActiveCategories();
        vm.setCategories(categories);

        // Header mega-menu: category -> provider lobbies
        List<NavCategoryDto> nav = new ArrayList<>();
        if (categories != null) {
            for (var c : categories) {
                NavCategoryDto n = new NavCategoryDto();
                n.setCategory(c);
                try {
                    n.setLobbies(repo.findLobbiesByCategoryId(c.getId(), 8));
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
                    s.setLobbies(repo.findLobbiesByCategoryId(c.getId(), 10));
                } catch (Exception ex) {
                    s.setLobbies(Collections.emptyList());
                }

                // featured games
                try {
                    s.setGames(repo.findGamesByCategoryId(c.getId(), 8));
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
        vm.setHotGames(hot);

        vm.setNewGames(repo.findNewGames(12));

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
}
