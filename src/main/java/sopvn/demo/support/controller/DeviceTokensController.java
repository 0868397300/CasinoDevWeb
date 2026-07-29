	package sopvn.demo.support.controller;
	
	import java.time.LocalDateTime;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
	import org.springframework.ui.Model;
	import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import sopvn.demo.support.entity.DeviceTokenEntity;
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
		public String index(
				@RequestParam(defaultValue = "0") int page,
				@RequestParam(defaultValue = "10") int size,
				Model model) {


			Page<DeviceTokenEntity> tokens =
			        deviceTokensRepository.findAllWithUser(
			                PageRequest.of(page, size));


			model.addAttribute("tokens", tokens);


			model.addAttribute("activeModule", "SUPPORT");
			model.addAttribute("activeTab", "DEVICE_TOKEN");


			return "admin/support/DeviceToken";
		}
		
		
		
		
		@PostMapping("/deviceToken/revoke/{id}")
		public String revokeToken(
		        @PathVariable Long id
		) {

		    DeviceTokenEntity token = 
		    		deviceTokensRepository.findById(id)
		            .orElseThrow();

		    token.setRevokedAt(LocalDateTime.now());

		    deviceTokensRepository.save(token);


		    return "redirect:/admin/deviceToken";
		}
	}
