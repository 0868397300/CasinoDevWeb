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
        model.addAttribute("pageTitle", "GamingHub - Trang chủ");
        model.addAttribute("vm", homeService.buildHomeVm());

        // IMPORTANT: dynamic fragment insertion must pass template and fragment separately
        model.addAttribute("contentTemplate", "client/pages/home");
        model.addAttribute("contentFragment", "content");

        return "client/layout";
    }
}
