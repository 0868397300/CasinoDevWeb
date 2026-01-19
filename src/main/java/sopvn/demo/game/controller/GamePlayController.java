package sopvn.demo.game.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import sopvn.demo.game.service.DemoIdentityService;
import sopvn.demo.game.service.GameCatalogService;

@Controller("slotsGamePlayController")
public class GamePlayController {

    private final DemoIdentityService demoIdentityService;
    private final GameCatalogService gameCatalogService;

    public GamePlayController(DemoIdentityService demoIdentityService, GameCatalogService gameCatalogService) {
        this.demoIdentityService = demoIdentityService;
        this.gameCatalogService = gameCatalogService;
    }

    @GetMapping("/games/{code}/play")
    public String play(@PathVariable("code") String code, Model model, HttpSession session) {
        // Ensure a demo user exists (project currently has no auth).
        var ctx = demoIdentityService.ensureDemoContext(session);

        var game = gameCatalogService.findByCode(code);
        model.addAttribute("game", game);
        model.addAttribute("demo", ctx);
        model.addAttribute("pageTitle", game != null ? game.name() : "Game");

        // Render Mahjong-ways-style slots for SLOTS_MJ_01; everything else = coming soon.
        if (game != null && "SLOTS_MJ_01".equalsIgnoreCase(game.code())) {
            model.addAttribute("contentTemplate", "client/pages/games/slots-mj");
            model.addAttribute("contentFragment", "content");
            return "client/layout";
        }

        model.addAttribute("contentTemplate", "client/pages/games/coming-soon");
        model.addAttribute("contentFragment", "content");
        return "client/layout";
    }
}
