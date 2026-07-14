package sopvn.demo.admin.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import sopvn.demo.admin.service.AdminDashboardService;
import java.util.Map;

@Controller
@RequestMapping("/admin")
public class DashboardController {

    private final AdminDashboardService adminDashboardService;

    public DashboardController(AdminDashboardService adminDashboardService) {
        this.adminDashboardService = adminDashboardService;
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        // Đánh dấu để Sidebar tô đậm mục Dashboard
        model.addAttribute("activeModule", "DASHBOARD");
        
        // Lấy dữ liệu thống kê từ Service
        Map<String, Object> dashboardData = adminDashboardService.getDashboardData();
        model.addAllAttributes(dashboardData);
        
        return "admin/dashboard";
    }
    
    // Redirect mặc định /admin -> /admin/dashboard
    @GetMapping
    public String adminHome() {
        return "redirect:/admin/dashboard";
    }
}