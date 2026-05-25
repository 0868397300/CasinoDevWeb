package sopvn.demo.gamedt.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.core.service.HomeService;
import sopvn.demo.core.service.WalletService;
import sopvn.demo.game.service.GameCatalogService;

@Controller
public class JewelDtPageController {

    private final WalletService walletService;
    private final HomeService homeService;
    private final GameCatalogService gameCatalogService;

    public JewelDtPageController(WalletService walletService,
                                 HomeService homeService,
                                 GameCatalogService gameCatalogService) {
        this.walletService = walletService;
        this.homeService = homeService;
        this.gameCatalogService = gameCatalogService;
    }

    @GetMapping({"/gamedt/jewel", "/games/JEWEL_DT_01/play"})
    public String page(Model model, HttpSession session) {
        Long userId = AuthSession.getUserId(session);
        if (userId == null) {
            return "redirect:/auth/login?requireLogin=1";
        }

        Long walletId = walletService.ensureWallet(userId);
        long chipBalance = walletService.getAvailableBalance(walletId);

        var game = gameCatalogService.findByCode("JEWEL_DT_01");

        model.addAttribute("game", game);
        model.addAttribute("userId", userId);
        model.addAttribute("walletId", walletId);
        model.addAttribute("chipBalance", chipBalance);
        model.addAttribute("pageTitle", "Đào đá - Jewel Clicker");
        model.addAttribute("vm", homeService.buildHomeVm());

        model.addAttribute("contentTemplate", "client/pages/gamedt/jewel");
        model.addAttribute("contentFragment", "content");

        return "client/game-layout";
    }
}