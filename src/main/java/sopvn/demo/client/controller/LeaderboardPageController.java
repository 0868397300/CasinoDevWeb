package sopvn.demo.client.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import sopvn.demo.core.service.HomeService;

@Controller
public class LeaderboardPageController {

    private final HomeService homeService;

    public LeaderboardPageController(HomeService homeService) {
        this.homeService = homeService;
    }

    @GetMapping("/leaderboard")
    public String leaderboard(Model model) {
        model.addAttribute("pageTitle", "Bảng xếp hạng - GamingHub");
        model.addAttribute("vm", homeService.buildHomeVm());
        model.addAttribute("contentTemplate", "client/pages/leaderboard");
        model.addAttribute("contentFragment", "content");
        return "client/layout";
    }
}
