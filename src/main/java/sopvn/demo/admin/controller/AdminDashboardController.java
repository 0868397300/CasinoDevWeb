package sopvn.demo.admin.controller;

import sopvn.demo.admin.service.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class AdminDashboardController {

    private final DashboardService dashboardService;

    public AdminDashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/admin")
    public String dashboard(Model model) {
        model.addAttribute("pageTitle", "Admin Dashboard");
        model.addAttribute("stats", dashboardService.getStats());
        model.addAttribute("recentActivities", dashboardService.getRecentActivities());
        return "admin/dashboard";
    }
}
