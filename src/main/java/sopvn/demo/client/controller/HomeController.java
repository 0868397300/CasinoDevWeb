package sopvn.demo.client.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import sopvn.demo.client.service.HomeService;

@Controller
public class HomeController {

    private final HomeService homeService;

    public HomeController(HomeService homeService) {
        this.homeService = homeService;
    }

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("pageTitle", "CasinoSim - Sảnh game");
        model.addAttribute("vm", homeService.buildHomeVm());
        return "client/home";
    }
}
