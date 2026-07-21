package sopvn.demo.admin.controller;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import sopvn.demo.admin.entity.AdminActionEntity;
import sopvn.demo.admin.entity.AuditLogEntity;
import sopvn.demo.admin.repository.AdminActionRepository;
import sopvn.demo.admin.repository.AuditLogRepository;
import sopvn.demo.core.entity.RoleEntity;
import sopvn.demo.core.repository.UserRepository;

@Controller
@RequestMapping("/admin")
public class AdminController {

	private final AdminActionRepository adminActionRepository;
	private final UserRepository userRepository;
//	private final AuditLogRepository auditLogRepository;

	public AdminController(AdminActionRepository adminActionRepository, UserRepository userRepository,
			AuditLogRepository auditLogRepository) {
		this.auditLogRepository = auditLogRepository;
		this.adminActionRepository = adminActionRepository;
		this.userRepository = userRepository;
	}

	@GetMapping("/audit_action")
	public String index(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "desc") String sort,

			@RequestParam(required = false) String action, @RequestParam(required = false) String target,
			@RequestParam(required = false) Long admin,
			@RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate to, Model model) {
		LocalDateTime fromTime = null;
		LocalDateTime toTime = null;

		if (from != null) {
			fromTime = from.atStartOfDay();
		}

		if (to != null) {
			toTime = to.plusDays(1).atStartOfDay().minusNanos(1);
		}

		Sort sorting;

		if (sort.equals("asc")) {
			sorting = Sort.by("createdAt").ascending();
		} else {
			sorting = Sort.by("createdAt").descending();
		}

		PageRequest pageable = PageRequest.of(page, 8, sorting);

		Page<AdminActionEntity> actions = adminActionRepository.search(action, target, admin, fromTime, toTime,
				pageable);

		model.addAttribute("sort", sort);
		model.addAttribute("allActions", adminActionRepository.findAllActionTypes());

		model.addAttribute("allTargets", adminActionRepository.findAllTargetTypes());

		model.addAttribute("allAdmins", userRepository.findAll());

		model.addAttribute("currentPage", page);
		model.addAttribute("pageSize", 8);
		model.addAttribute("actions", actions);
		model.addAttribute("activeModule", "ADMIN_AUDIT");
		model.addAttribute("activeTab", "ACTION");
		return "admin/admin/AdminActionIndex";
	}

	@Autowired
	private AuditLogRepository auditLogRepository;
	@GetMapping("/audit_log")
	public String index(

			@RequestParam(defaultValue = "0") int page,

			@RequestParam(required = false) Long actor,

			@RequestParam(required = false) String role,

			@RequestParam(required = false) String action,

			@RequestParam(required = false) String targetType,

			@RequestParam(required = false) Long targetId,

			@RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate from,

			@RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate to,

			Model model) {

		LocalDateTime fromTime = null;
		LocalDateTime toTime = null;

		if (from != null) {
			fromTime = from.atStartOfDay();
		}

		if (to != null) {
			toTime = to.plusDays(1).atStartOfDay().minusNanos(1);
		}

		if (role != null && role.isBlank()) {
			role = null;
		}

		if (action != null && action.isBlank()) {
			action = null;
		}

		if (targetType != null && targetType.isBlank()) {
			targetType = null;
		}

		PageRequest pageable = PageRequest.of(page, 7, Sort.by("createdAt").descending());

		Page<AuditLogEntity> logs = auditLogRepository.search(actor, role, action, targetType, targetId, fromTime,
				toTime, pageable);

		model.addAttribute("allActors", userRepository.findAll());

		model.addAttribute("allRoles", auditLogRepository.findAllRoles());

		model.addAttribute("allActions", auditLogRepository.findAllActions());

		model.addAttribute("allTargetTypes", auditLogRepository.findAllTargetTypes());

		model.addAttribute("logs", logs);

		model.addAttribute("currentPage", page);

		model.addAttribute("pageSize", 7);

		model.addAttribute("activeModule", "ADMIN_AUDIT");
		model.addAttribute("activeTab", "LOG");

		return "admin/admin/AdminAuditLog";
	}
	
	
	
	
//	@GetMapping("/audit_log")
//	public String index(
//	        @RequestParam(required = false) Long actor,
//
//	        @RequestParam(required = false) String role,
//
//	        @RequestParam(required = false) String action,
//
//	        @RequestParam(required = false) String targetType,
//
//	        @RequestParam(required = false) Long targetId,
//
//	        @RequestParam(required = false)
//	        @DateTimeFormat(pattern = "yyyy-MM-dd")
//	        LocalDate from,
//
//	        @RequestParam(required = false)
//	        @DateTimeFormat(pattern = "yyyy-MM-dd")
//	        LocalDate to,
//
//	        Model model) {
//
//
//	    LocalDateTime fromTime = null;
//	    LocalDateTime toTime = null;
//
//
//	    if (from != null) {
//	        fromTime = from.atStartOfDay();
//	    }
//
//
//	    if (to != null) {
//	        toTime = to.plusDays(1)
//	                  .atStartOfDay()
//	                  .minusNanos(1);
//	    }
//
//
//
//	    if (role != null && role.isBlank()) {
//	        role = null;
//	    }
//
//	    if (action != null && action.isBlank()) {
//	        action = null;
//	    }
//
//	    if (targetType != null && targetType.isBlank()) {
//	        targetType = null;
//	    }
//
//
//
//	    List<AuditLogEntity> logs =
//	            auditLogRepository.search(
//	                    actor,
//	                    role,
//	                    action,
//	                    targetType,
//	                    targetId,
//	                    fromTime,
//	                    toTime
//	            );
//
//
//
//	    model.addAttribute("allActors",
//	            userRepository.findAll());
//
//
//	    model.addAttribute("allRoles",
//	            auditLogRepository.findAllRoles());
//
//
//	    model.addAttribute("allActions",
//	            auditLogRepository.findAllActions());
//
//
//	    model.addAttribute("allTargetTypes",
//	            auditLogRepository.findAllTargetTypes());
//
//
//	    model.addAttribute("logs", logs);
//
//
//	    model.addAttribute("activeModule", "USERS");
//	    model.addAttribute("activeTab", "LOG");
//
//
//	    return "admin/admin/AdminAuditLog";
//	}



}
