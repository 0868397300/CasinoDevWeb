package sopvn.demo.support.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import sopvn.demo.support.repository.DeviceTokensRepository;
import sopvn.demo.support.repository.SupportNotificationRepository;

@Controller
@RequestMapping("/admin")

public class NotificationsController {
	
	

	private SupportNotificationRepository notificationsRepository;

	public NotificationsController(SupportNotificationRepository notificationsRepository) {
		this.notificationsRepository = notificationsRepository;

	}

	
	
	
	@GetMapping("/notification")

public String index(Model model) {
		
		
		   model.addAttribute("activeModule", "SUPPORT");
		    model.addAttribute("activeTab", "NOTIFICATION");
		return "admin/support/Notifications" ; 

	}
}
