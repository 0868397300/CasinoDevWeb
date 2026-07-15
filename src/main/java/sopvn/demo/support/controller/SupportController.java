package sopvn.demo.support.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import sopvn.demo.core.repository.UserRepository;

@Controller
@RequestMapping("/admin")
public class SupportController {

	
	private UserRepository userRepository ; 
	
	public SupportController(UserRepository userRepository) {
		this.userRepository = userRepository ; 
		
	}
	
	
	@GetMapping("support") 
	public String index() {
		
		return "admin/support/SupportIndex" ; 
	}
	
	
	
	
	
	
}
