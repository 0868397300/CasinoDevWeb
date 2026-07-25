package sopvn.demo.core.controller;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import sopvn.demo.admin.repository.AdminActionRepository;
import sopvn.demo.admin.repository.AuditLogRepository;
import sopvn.demo.core.entity.OtpRequestEntity;
import sopvn.demo.core.repository.OtpRequestRepository;
import sopvn.demo.core.repository.UserRepository;

@Controller
@RequestMapping("/admin")

public class OtpRequestController {

	private final OtpRequestRepository otpRequestRepository;

	public OtpRequestController(OtpRequestRepository otpRequestRepository) {
		this.otpRequestRepository = otpRequestRepository;

	}

//	@GetMapping("/OTP")
//	public String index(@RequestParam(defaultValue = "0") int page, Model model) {
//
//		Page<OtpRequestEntity> otps = otpRequestRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(page, 10));
//
//		model.addAttribute("otps", otps);
//
//		model.addAttribute("activeModule", "USERS");
//		model.addAttribute("activeTab", "OTP");
//		return "admin/core/OTPRequest";
//	}

	@GetMapping("/OTP")
	public String index(

	        @RequestParam(required = false) String username,
	        @RequestParam(required = false) String channel,
	        @RequestParam(defaultValue = "0") int page,

	        Model model) {
	    System.out.println("===== OTP CONTROLLER =====");

	    PageRequest pageable = PageRequest.of(page, 7);
	    System.out.println("Before repository");

	    Page<OtpRequestEntity> otps =
	            otpRequestRepository.searchOtpRequests(
	                    username,
	                    channel,
	                    pageable
	            );
	    System.out.println("After repository");

	    model.addAttribute("otps", otps);
	    System.out.println("Before return");

	    model.addAttribute("currentPage", page);
	    model.addAttribute("pageSize", 7);

	    model.addAttribute("activeModule", "USERS");
	    model.addAttribute("activeTab", "OTP");

	    return "admin/core/OTPRequest";
	}
	
	
	
}
