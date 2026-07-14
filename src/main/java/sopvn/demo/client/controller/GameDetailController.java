package sopvn.demo.client.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.client.service.GameDetailService;
import sopvn.demo.client.viewmodel.GameDetailVm;
import sopvn.demo.core.service.HomeService;

@Controller
public class GameDetailController {

    private final GameDetailService gameDetailService;
    private final HomeService homeService;

    public GameDetailController(GameDetailService gameDetailService, HomeService homeService) {
        this.gameDetailService = gameDetailService;
        this.homeService = homeService;
    }

    @GetMapping("/games/{code}/detail")
    public String gameDetail(@PathVariable("code") String code,
                             HttpSession session,
                             Model model) {
        Long userId = AuthSession.getUserId(session);
        GameDetailVm game = gameDetailService.getGameDetail(code, userId);

        if (game == null) {
            return "redirect:/";
        }

        model.addAttribute("pageTitle", game.getName() + " - Chi tiết Game - GamingHub");
        model.addAttribute("game", game);
        model.addAttribute("vm", homeService.buildHomeVm(userId));

        // Use standard Thymeleaf fragment insertion pattern
        model.addAttribute("contentTemplate", "client/pages/game-detail");
        model.addAttribute("contentFragment", "content");

        return "client/layout";
    }
}
