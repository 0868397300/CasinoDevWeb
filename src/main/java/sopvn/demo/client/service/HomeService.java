package sopvn.demo.client.service;

import org.springframework.stereotype.Service;
import sopvn.demo.client.dto.HomePageVm;
import sopvn.demo.client.repository.HomeRepository;

@Service
public class HomeService {

    private final HomeRepository repo;

    public HomeService(HomeRepository repo) {
        this.repo = repo;
    }

    public HomePageVm buildHomeVm() {
        HomePageVm vm = new HomePageVm();
        vm.setKpi(repo.loadKpi());
        vm.setCategories(repo.findActiveCategories());

        var hot = repo.findHotGamesByStakeLast7Days(12);
        if (hot == null || hot.isEmpty()) {
            hot = repo.findNewGames(12);
        }
        vm.setHotGames(hot);

        vm.setNewGames(repo.findNewGames(12));
        vm.setJackpots(repo.findJackpotsTop(5));

        return vm;
    }
}
