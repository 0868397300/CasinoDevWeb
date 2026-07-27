package sopvn.demo.core.controller;

import java.time.LocalDateTime;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import jakarta.transaction.Transactional;
import sopvn.demo.admin.repository.AdminActionRepository;
import sopvn.demo.admin.repository.AuditLogRepository;
import sopvn.demo.core.repository.RefreshTokenRepository;
import sopvn.demo.core.repository.UserRepository;
import sopvn.demo.core.entity.RefreshTokenEntity;


@Controller
@RequestMapping("/admin")

public class RefreshTokenController {

	private final RefreshTokenRepository refreshTokenRepository;
	public RefreshTokenController(RefreshTokenRepository refreshTokenRepository) {
		this.refreshTokenRepository = refreshTokenRepository;
		
	}
	
	
	
		@GetMapping("/refresh")public String index( @RequestParam(defaultValue = "0") int page,
				 @RequestParam(defaultValue = "") String username,

			        @RequestParam(defaultValue = "") String platform,

			        @RequestParam(defaultValue = "") String status,

			        
			        Model model) {

			
			
			

			
			
			
//		    Page<RefreshTokenEntity> sessions =
//		            refreshTokenRepository.findAllWithUserAndDevice(
//		                    PageRequest.of(page, 7));
		    PageRequest pageable = PageRequest.of(page, 7);

			   Page<RefreshTokenEntity> sessions =
			            refreshTokenRepository.search(
			                    username,
			                    platform,
			                    status,
	pageable);

		    
		    model.addAttribute("allPlatforms",
		            refreshTokenRepository.findAllPlatforms());
		    model.addAttribute("pageSize", 7);

		    model.addAttribute("sessions", sessions);
		    model.addAttribute("currentPage", page);

			model.addAttribute("activeModule", "USERS");
			model.addAttribute("activeTab", "REFRESH");
		
			return "admin/core/Refresh";
		}
		@Transactional
		@GetMapping("/refresh/revoke/{id}")
		public String revoke(@PathVariable UUID id) {

		    refreshTokenRepository.revoke(id, LocalDateTime.now());

		    return "redirect:/admin/refresh";
		}

	}
		