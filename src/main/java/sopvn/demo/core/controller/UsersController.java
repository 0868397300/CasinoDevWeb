package sopvn.demo.core.controller;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.transaction.Transactional;
import sopvn.demo.core.dto.ChangeRoleRequest;
import sopvn.demo.core.entity.RoleEntity;
import sopvn.demo.core.entity.SecurityEventEntity;
import sopvn.demo.core.entity.UserDeviceEntity;
import sopvn.demo.core.entity.UserEntity;
import sopvn.demo.core.repository.*;

import sopvn.demo.core.service.OtpService;
import sopvn.demo.core.service.UsersService;
import sopvn.demo.core.util.UserAgentUtil;
import sopvn.demo.payment.repository.DepositOrderRepository;
import sopvn.demo.payment.repository.WithdrawRequestRepository;

import sopvn.demo.wallet.entity.WalletEntity;
import sopvn.demo.wallet.repository.WalletRepository;
import sopvn.demo.*;

@Controller
@RequestMapping("/admin")
public class UsersController {

	private final UserRepository userRepository;
	private final WalletRepository walletRepository;
	private final SecurityEventRepository securityEventRepository;
	private final UserDeviceRepository userDeviceRepository;
	private final RoleRepository roleRepository;

	private final DepositOrderRepository depositOrderRepository;
	private final WithdrawRequestRepository withdrawRequestRepository;

	private final OtpService otpService;

	@Autowired
	private UsersService userService;

//	@GetMapping("/users")
//    public String index() {
//        return "admin/users/IndexUsers";
//    }

	public UsersController(UserRepository userRepository, WalletRepository walletRepository,
			SecurityEventRepository securityEventRepository, UserDeviceRepository userDeviceRepository,
			OtpService otpService, DepositOrderRepository depositOrderRepository, RoleRepository roleRepository,
			WithdrawRequestRepository withdrawRequestRepository) {

		this.userRepository = userRepository;
		this.walletRepository = walletRepository;
		this.securityEventRepository = securityEventRepository;
		this.userDeviceRepository = userDeviceRepository;

		this.otpService = otpService;
		this.roleRepository = roleRepository;

		this.depositOrderRepository = depositOrderRepository;
		this.withdrawRequestRepository = withdrawRequestRepository;

	};

	@GetMapping("/users")
	public String index(
			@RequestParam(required = false) String username,
	        @RequestParam(required = false) String email,
	        @RequestParam(required = false) String phone,
	        @RequestParam(required = false) String status,
	        @RequestParam(required = false) String role,
			@RequestParam(defaultValue = "0") int page, Model model) {
//		List<UserEntity> users = userRepository.findAll(); 
//		Page<UserEntity> users = userRepository.findAll(PageRequest.of(page, 7));
	    PageRequest pageable = PageRequest.of(page, 7);

		Page<UserEntity> users = userRepository.searchUsers(
	            username,
	            email,
	            phone,
	            status,
	            role,
	            pageable
	    );

		List<RoleEntity> allRoles = roleRepository.findAll();
		
		int totalPages = users.getTotalPages();

		int startPage = Math.max(0, page - 2);
		int endPage = Math.min(totalPages - 1, page + 2);

		model.addAttribute("startPage", startPage);
		model.addAttribute("endPage", endPage);
		
		
		
		
		
		
		
		
        model.addAttribute("activeModule", "USERS");
        model.addAttribute("activeTab", "USERS");
		model.addAttribute("pageSize", 7);
	    model.addAttribute("currentPage", page);
		model.addAttribute("users", users);
		model.addAttribute("allRoles", allRoles);
		return "admin/users/IndexUsers";
	}

	@GetMapping("/users/{uname}")
	public String getUserDetail(@PathVariable("uname") String username,
			@RequestParam(defaultValue = "desc") String sort, Model model) {
		System.out.println("Đã nhận được yêu cầu xem chi tiết cho user: " + username);

		UserEntity user = userRepository.findByUsername(username)
				.orElseThrow(() -> new RuntimeException("User không tồn tại!"));

		WalletEntity wallet = walletRepository.findByUserId(user.getId()).orElse(null);
		
		
		
		List<UserDeviceEntity> devices =
		        userDeviceRepository.findByUserIdOrderByLastSeenAtDesc(user.getId());
		
		
		
		if (wallet == null) {
			System.out.println("wallet null");
		}

		List<SecurityEventEntity> events;

		if ("asc".equals(sort)) {
			events = securityEventRepository.findByUserIdOrderByCreatedAtAsc(user.getId());
		} else {
			events = securityEventRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
		}

		for (SecurityEventEntity event : events) {
			event.setBrowser(UserAgentUtil.getBrowser(event.getUserAgent()));
		}

		model.addAttribute("sort", sort);

		BigDecimal totalDeposit = depositOrderRepository.getTotalDepositoryByUserId(user.getId());

		Long totalWithdraw = withdrawRequestRepository.getTotalWithdrawByUserId(user.getId());

		Long currentBalance = walletRepository.findByUserId(user.getId()).map(WalletEntity::getAvailableBalance)
				.orElse(0L);
		BigDecimal netProfit = totalDeposit.subtract(BigDecimal.valueOf(totalWithdraw == null ? 0L : totalWithdraw))
				.subtract(BigDecimal.valueOf(currentBalance == null ? 0l : currentBalance));

		model.addAttribute("devices", devices);
		model.addAttribute("w", wallet);
		model.addAttribute("userData", user);
		model.addAttribute("e", events);
		model.addAttribute("totalDeposit", totalDeposit);
		model.addAttribute("wt", totalWithdraw);
		model.addAttribute("currentBalance", currentBalance);
		model.addAttribute("netProfit", netProfit);
		return "admin/users/UserDetails";

	}

	@PostMapping("/users/{uname}/send-otp")
	@ResponseBody
	public String sendOtp(@PathVariable("uname") String username) {

		UserEntity user = userRepository.findByUsername(username)
				.orElseThrow(() -> new RuntimeException("User not found"));

		otpService.sendOtp(user.getId(), OtpService.CHANNEL_EMAIL, OtpService.PURPOSE_PASSWORD);

		return "OTP sent";
	}

	@PostMapping("/users/{id}/lock")
	public String lockUser(@PathVariable Long id) {
		UserEntity user = userRepository.findById(id).orElseThrow(() -> new RuntimeException("User not found"));

		if ("ACTIVE".equals(user.getStatus())) {
			user.setStatus("LOCKED");
		} else if ("LOCKED".equals(user.getStatus())) {
			user.setStatus("ACTIVE");
		}

		userRepository.save(user);

		return "redirect:/admin/users/" + user.getUsername();
	}

	@PostMapping("/users/{username}/unlink-bank")
	public String unlinkBank(@PathVariable String username, RedirectAttributes redirectAttributes) {

		userService.unlinkBank(username);

		redirectAttributes.addFlashAttribute("success", "Bank account has been unlinked successfully.");

		return "redirect:/admin/users/" + username;
	}

	@PostMapping("/users/change-role")
	@ResponseBody
	public String changeRole(@RequestBody ChangeRoleRequest request) {

		System.out.println("username = " + request.getUsername());
		System.out.println("roleId = " + request.getRoleId());

		userService.changeRole(request.getUsername(), request.getRoleId());

		return "OK";
	}
	
	
	
	@PostMapping("/devices/{id}/block")
	@Transactional
	public String blockDevice(
	        @PathVariable UUID id,
	        @RequestParam String reason) {

	    UserDeviceEntity device = userDeviceRepository.findById(id)
	            .orElseThrow(() -> new RuntimeException("Device not found"));

	    device.setStatus("BLOCKED");
	    device.setBlockedReason(reason);
	    device.setBlockedAt(LocalDateTime.now());

	    userDeviceRepository.save(device);

	    // Thu hồi refresh token của đúng thiết bị này
	    userDeviceRepository.revokeTokensByDeviceIds(
	            device.getUser().getId(),
	            List.of(device.getId())
	    );

	    return "redirect:/admin/users/" + device.getUser().getUsername();
	}
	
	@PostMapping("/devices/{id}/unlock")
	@Transactional
	public String unlockDevice(@PathVariable UUID id) {

	    UserDeviceEntity device = userDeviceRepository.findById(id)
	            .orElseThrow(() -> new RuntimeException("Device not found"));

	    device.setStatus("ACTIVE");
	    device.setBlockedAt(null);
	    device.setBlockedReason(null);
	    device.setBlockedBy(null);

	    userDeviceRepository.save(device);

	    return "redirect:/admin/users/" + device.getUser().getUsername();
	}

//	
//	@GetMapping("details")
//	public String index() {
//		List<UserEntity> users = userRepository.findByUsername(username) ;
//		model.addAtribute("users", user) ; 
//		return "admin/users/UserDetails" ; 
//	}
}
