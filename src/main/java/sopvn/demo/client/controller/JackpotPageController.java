package sopvn.demo.client.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import sopvn.demo.core.service.HomeService;

@Controller
public class JackpotPageController {

    private final HomeService homeService;

    public JackpotPageController(HomeService homeService) {
        this.homeService = homeService;
    }

    @GetMapping("/jackpot/winners")
    public String winners(Model model) {
        model.addAttribute("pageTitle", "Jackpot History - GamingHub");
        model.addAttribute("vm", homeService.buildHomeVm());
        model.addAttribute("contentTemplate", "client/pages/jackpot-winners");
        model.addAttribute("contentFragment", "content");
        return "client/layout";
    }
}