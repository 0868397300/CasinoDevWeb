package sopvn.demo.support.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import sopvn.demo.support.repository.DeviceTokensRepository;
import sopvn.demo.support.repository.SupportTicketRepository;

@Controller
@RequestMapping("/admin")
public class DeviceTokensController {
	

	private DeviceTokensRepository deviceTokensRepository;

	public DeviceTokensController(DeviceTokensRepository deviceTokensRepository) {
		this.deviceTokensRepository = deviceTokensRepository;

	}

	
	
	
	
	@GetMapping("/deviceToken")

public String index(Model model) {
		
		
		   model.addAttribute("activeModule", "SUPPORT");
		    model.addAttribute("activeTab", "DEVICE_TOKEN");
		return "admin/support/DeviceToken" ; 

	}
}
