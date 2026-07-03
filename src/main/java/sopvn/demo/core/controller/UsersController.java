package sopvn.demo.core.controller;

import java.util.List;


import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import sopvn.demo.core.entity.SecurityEventEntity;
import sopvn.demo.core.entity.UserEntity;
import sopvn.demo.core.repository.*;
import sopvn.demo.core.service.OtpService;
import sopvn.demo.wallet.entity.WalletEntity;
import sopvn.demo.wallet.repository.WalletRepository;
import sopvn.demo.*;

@Controller
@RequestMapping("/admin")
public class UsersController {

	private final UserRepository userRepository ; 
	private final WalletRepository walletRepository ; 
	private final SecurityEventRepository securityEventRepository ; 
	private final UserDeviceRepository userDeviceRepository ; 
	private final OtpService otpService;
	
	
//	@GetMapping("/users")
//    public String index() {
//        return "admin/users/IndexUsers";
//    }
	
	
	
	public UsersController(UserRepository userRepository, WalletRepository walletRepository, SecurityEventRepository securityEventRepository, UserDeviceRepository userDeviceRepository, OtpService otpService) {
		this.userRepository = userRepository ; 
		this.walletRepository = walletRepository ; 
		this.securityEventRepository = securityEventRepository ; 
		this.userDeviceRepository = userDeviceRepository ; 
		this.otpService = otpService ; 
		
	} ; 
	
	
	
	
	
	@GetMapping("/users")
	public String index(Model model) {
		List<UserEntity> users = userRepository.findAll(); 
		model.addAttribute("users", users) ; 
		return "admin/users/IndexUsers" ; 
	}
	
	
	
	@GetMapping("/users/{uname}")
	public String getUserDetail(@PathVariable("uname") String username, Model model) {
		System.out.println("Đã nhận được yêu cầu xem chi tiết cho user: " + username);
		
		
	    UserEntity user = userRepository.findByUsername(username)
	            .orElseThrow(() -> new RuntimeException("User không tồn tại!"));
	    
	    WalletEntity wallet = walletRepository
	    		.findByUserId(user.getId())
	    		.orElse(null) ; 
	    
	    if(wallet == null) {
	    	System.out.println("wallet null");
	    }
	    
	    
	    List<SecurityEventEntity> events = securityEventRepository.findByUserId(user.getId())  ; 
	    
	    
	    
	    model.addAttribute("w", wallet) ; 
	    model.addAttribute("userData", user);
	    model.addAttribute("e",events) ; 
	    return "admin/users/UserDetails";
	    
	}
	
	
	
	
	
	@PostMapping("/users/{uname}/send-otp")
	@ResponseBody
	public String sendOtp(@PathVariable("uname") String username) {

	    UserEntity user = userRepository.findByUsername(username)
	            .orElseThrow(() -> new RuntimeException("User not found"));

	    otpService.sendOtp(
	            user.getId(),
	            OtpService.CHANNEL_EMAIL,
	            OtpService.PURPOSE_PASSWORD
	    );

	    return "OTP sent";
	}
	
	
//	
//	@GetMapping("details")
//	public String index() {
//		List<UserEntity> users = userRepository.findByUsername(username) ;
//		model.addAtribute("users", user) ; 
//		return "admin/users/UserDetails" ; 
//	}
}
