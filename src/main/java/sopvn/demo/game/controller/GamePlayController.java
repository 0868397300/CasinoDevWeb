package sopvn.demo.game.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.core.service.WalletService;
import sopvn.demo.game.service.GameCatalogService;

@Controller("slotsGamePlayController")
public class GamePlayController {

    private final GameCatalogService gameCatalogService;
    private final WalletService walletService;

    public GamePlayController(GameCatalogService gameCatalogService, WalletService walletService) {
        this.gameCatalogService = gameCatalogService;
        this.walletService = walletService;
    }

    @GetMapping("/games/{code}/play")
    public String play(@PathVariable("code") String code, Model model, HttpSession session) {
        // AuthRequiredInterceptor already guaranteed session user.
        Long userId = AuthSession.getUserId(session);
        if (userId == null) {
            return "redirect:/auth/login?requireLogin=1";
        }

        Long walletId = walletService.ensureWallet(userId);
        long bal = walletService.getAvailableBalance(walletId);

        var game = gameCatalogService.findByCode(code);
        model.addAttribute("game", game);
        model.addAttribute("userId", userId);
        model.addAttribute("walletId", walletId);
        model.addAttribute("chipBalance", bal);
        model.addAttribute("pageTitle", game != null ? game.name() : "Game");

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
