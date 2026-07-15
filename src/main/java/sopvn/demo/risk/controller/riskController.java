package sopvn.demo.risk.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import sopvn.demo.core.repository.UserDeviceRepository;
import sopvn.demo.core.repository.UserRepository;

@Controller
@RequestMapping("admin")
public class riskController {

	private UserRepository userRepository ; 
	
	
	public riskController(UserRepository userRepository) {
		this.userRepository = userRepository ; 
	}
	
	
	@GetMapping("risk") 
	public String index() {
		
		return "admin/risk/RiskIndex" ; 
	}
	
	
	
}
