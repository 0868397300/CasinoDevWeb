package sopvn.demo.admin.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/admin")
public class DashboardController {

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        // Đánh dấu để Sidebar tô đậm mục Dashboard
        model.addAttribute("activeModule", "DASHBOARD");
        
        // Trả về file: templates/admin/dashboard.html (Bạn cần tạo file này từ index.html)
        return "admin/dashboard";
    }
    
    // Redirect mặc định /admin -> /admin/dashboard
    @GetMapping
    public String adminHome() {
        return "redirect:/admin/dashboard";
    }
}