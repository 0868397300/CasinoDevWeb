package sopvn.demo.support.controller;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import sopvn.demo.support.entity.NotificationEntity;
import sopvn.demo.support.entity.NotificationReceiptEntity;
import sopvn.demo.support.repository.DeviceTokensRepository;
import sopvn.demo.support.repository.NotificationReceiptRepository;
import sopvn.demo.support.repository.SupportNotificationRepository;

@Controller
@RequestMapping("/admin")
public class NotificationsController {

	private final SupportNotificationRepository notificationsRepository;
	private final NotificationReceiptRepository receiptRepository;

	
	
	public NotificationsController(SupportNotificationRepository notificationsRepository,NotificationReceiptRepository receiptRepository) {

		this.notificationsRepository = notificationsRepository;
		this.receiptRepository = receiptRepository;


	}

	@GetMapping("/notification")
	public String index(

			@RequestParam(defaultValue = "1") int page,

			@RequestParam(defaultValue = "") String keyword,

			Model model) {

		int pageSize = 10;

		Page<NotificationEntity> notifications;

		if (keyword.isBlank()) {

			notifications = notificationsRepository.findAllNotifications(PageRequest.of(page - 1, pageSize));

		} else {

			notifications = notificationsRepository.search(keyword, PageRequest.of(page - 1, pageSize));

		}

		model.addAttribute("notifications", notifications);

		model.addAttribute("keyword", keyword);

		model.addAttribute("currentPage", page);

		model.addAttribute("pageSize", pageSize);

		model.addAttribute("activeModule", "SUPPORT");

		model.addAttribute("activeTab", "NOTIFICATION");

		return "admin/support/Notifications";

	}
	
	@GetMapping("/notification/{id}")
	public String detail(
	        @PathVariable Long id,
	        @RequestParam(defaultValue="1")
	        int page,
	        Model model){


	    NotificationEntity notification =
	            notificationsRepository
	            .findById(id)
	            .orElseThrow();



	    Page<NotificationReceiptEntity> receipts =
	            receiptRepository.findByNotificationId(
	                    id,
	                    PageRequest.of(
	                            page-1,
	                            10
	                    ));



	    model.addAttribute(
	            "notification",
	            notification);



	    model.addAttribute(
	            "receipts",
	            receipts);



	    model.addAttribute(
	            "totalUsers",
	            receiptRepository.countTotal(id));



	    model.addAttribute(
	            "readUsers",
	            receiptRepository.countRead(id));



	    model.addAttribute(
	            "unreadUsers",
	            receiptRepository.countUnread(id));



	    model.addAttribute(
	            "activeModule",
	            "SUPPORT");


	    model.addAttribute(
	            "activeTab",
	            "NOTIFICATION");


	    return 
	    "admin/support/NotificationDetail";

	}
	
	
	

}
