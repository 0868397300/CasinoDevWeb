package sopvn.demo.risk.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import sopvn.demo.core.repository.UserRepository;

@Controller
@RequestMapping("/admin")
public class RiskEventController {
	private UserRepository userRepository ; 
	
	
	public RiskEventController(UserRepository userRepository) {
		this.userRepository = userRepository ; 
	}
	
	
	@GetMapping("riskEvent") 
	public String index(Model model) {
		
		
		
		
	    model.addAttribute("activeModule", "AUDIT");
        model.addAttribute("activeTab", "EVENT");
		return "admin/risk/RiskEvent" ; 
	}
}
