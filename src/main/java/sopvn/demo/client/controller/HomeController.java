package sopvn.demo.client.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import sopvn.demo.core.dto.GameCardDto;
import sopvn.demo.core.service.HomeService;

import java.util.List;

@Controller
public class HomeController {

    private final HomeService homeService;

    public HomeController(HomeService homeService) {
        this.homeService = homeService;
    }

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("pageTitle", "GamingHub - Trang chủ");
        model.addAttribute("vm", homeService.buildHomeVm());

        // IMPORTANT: dynamic fragment insertion must pass template and fragment separately
        model.addAttribute("contentTemplate", "client/pages/home");
        model.addAttribute("contentFragment", "content");

        return "client/layout";
    }

    @GetMapping("/api/lobbies/{providerId}/games")
    @ResponseBody
    public List<GameCardDto> lobbyGames(@PathVariable("providerId") Long providerId,
                                        @RequestParam(value = "categoryId", required = false) Long categoryId) {
        return homeService.findLobbyGames(categoryId, providerId);
    }

}
