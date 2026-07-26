package sopvn.demo.support.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import sopvn.demo.support.repository.DeviceTokensRepository;
import sopvn.demo.support.repository.FAQRepository;

@Controller
@RequestMapping("/admin")
public class FAQController {


	private FAQRepository FAQRepsitory;

	public FAQController(FAQRepository FAQRepsitory) {
		this.FAQRepsitory = FAQRepsitory;

	}
	@GetMapping("/faq")

 String index(Model model) {
		
		
		   model.addAttribute("activeModule", "SUPPORT");
		    model.addAttribute("activeTab", "FAQ");
		return "admin/support/FAQ" ; 

	}

}
