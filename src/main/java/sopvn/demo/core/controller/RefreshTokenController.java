package sopvn.demo.core.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import sopvn.demo.admin.repository.AdminActionRepository;
import sopvn.demo.admin.repository.AuditLogRepository;
import sopvn.demo.core.repository.UserRepository;

@Controller
@RequestMapping("/admin")

public class RefreshTokenController {


//	private final AuditLogRepository auditLogRepository;

	public RefreshTokenController() {
		
	}
	
	@GetMapping("/refresh")
	public String index(Model model) {
		
		model.addAttribute("activeModule", "USERS");
		model.addAttribute("activeTab", "REFRESH");
		return "admin/core/Refresh" ; 
	}
	
	
	
}
