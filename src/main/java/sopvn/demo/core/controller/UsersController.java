package sopvn.demo.core.controller;

import java.math.BigDecimal;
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

import sopvn.demo.core.util.UserAgentUtil;
import sopvn.demo.payment.repository.DepositOrderRepository;
import sopvn.demo.payment.repository.WithdrawRequestRepository;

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
	
	

  
	private final DepositOrderRepository depositOrderRepository ; 
	private final WithdrawRequestRepository withdrawRequestRepository ; 

  
  
//	@GetMapping("/users")
//    public String index() {
//        return "admin/users/IndexUsers";
//    }
	
	
	

	public UsersController(UserRepository userRepository, WalletRepository walletRepository, SecurityEventRepository securityEventRepository, UserDeviceRepository userDeviceRepository, OtpService otpService) {

	public UsersController(UserRepository userRepository, WalletRepository walletRepository, SecurityEventRepository securityEventRepository, UserDeviceRepository userDeviceRepository, DepositOrderRepository depositOrderRepository, WithdrawRequestRepository withdrawRequestRepository) {

		this.userRepository = userRepository ; 
		this.walletRepository = walletRepository ; 
		this.securityEventRepository = securityEventRepository ; 
		this.userDeviceRepository = userDeviceRepository ; 

		this.otpService = otpService ; 
		

		this.depositOrderRepository = depositOrderRepository ; 
		this.withdrawRequestRepository = withdrawRequestRepository ; 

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
	    for (SecurityEventEntity event : events) {
	        event.setBrowser(
	            UserAgentUtil.getBrowser(event.getUserAgent())
	        );
	    }

	    
	    BigDecimal totalDeposit = depositOrderRepository.getTotalDepositoryByUserId(user.getId());
	    
	    Long totalWithdraw = withdrawRequestRepository.getTotalWithdrawByUserId(user.getId()) ; 
	    
	    Long currentBalance = walletRepository.findByUserId(user.getId())
	    		.map(WalletEntity::getAvailableBalance)
	    		.orElse(0L) ; 
	    BigDecimal netProfit = totalDeposit
	    		.subtract(BigDecimal.valueOf(totalWithdraw == null ? 0L : totalWithdraw))
	    		.subtract(BigDecimal.valueOf(currentBalance == null ? 0l : currentBalance)) ; 
	    
	    
	    
	    model.addAttribute("w", wallet) ; 
	    model.addAttribute("userData", user);
	    model.addAttribute("e",events) ; 
	    model.addAttribute("totalDeposit", totalDeposit) ; 
	    model.addAttribute("wt",totalWithdraw) ; 
	    model.addAttribute("currentBalance", currentBalance) ; 
	    model.addAttribute("netProfit", netProfit ) ; 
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
	@PostMapping("/users/{id}/lock")
	public String lockUser(@PathVariable Long id) {
		UserEntity user = userRepository.findById(id)
				 .orElseThrow(() -> new RuntimeException("User not found"));
		
		  if ("ACTIVE".equals(user.getStatus())) {
		        user.setStatus("LOCKED");
		    } else if ("LOCKED".equals(user.getStatus())) {
		        user.setStatus("ACTIVE");
		    }

		userRepository.save(user);
	    
	    return "redirect:/admin/users/" + user.getUsername() ; 
	}
	

	
	
//	
//	@GetMapping("details")
//	public String index() {
//		List<UserEntity> users = userRepository.findByUsername(username) ;
//		model.addAtribute("users", user) ; 
//		return "admin/users/UserDetails" ; 
//	}
}
