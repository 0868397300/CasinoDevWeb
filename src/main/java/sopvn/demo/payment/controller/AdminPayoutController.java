package sopvn.demo.payment.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import sopvn.demo.payment.entity.PayoutEventEntity;
import sopvn.demo.payment.entity.PayoutJobEntity;
import sopvn.demo.payment.service.AdminPaymentService;

import java.util.List;

@Controller
@RequestMapping("/admin/payments/payout-jobs")
public class AdminPayoutController {

    @Autowired
    private AdminPaymentService adminPaymentService;

    @GetMapping
    public String viewPayoutJobs(Model model,
                                 @RequestParam(required = false) String keyword,
                                 @RequestParam(required = false) String status,
                                 @RequestParam(defaultValue = "0") int page,
                                 @RequestParam(defaultValue = "15") int size) {
        
        Page<PayoutJobEntity> jobPage = adminPaymentService.getPayoutJobs(keyword, status, 
                PageRequest.of(page, size, Sort.by("requestedAt").descending()));

        model.addAttribute("jobPage", jobPage);
        model.addAttribute("keyword", keyword);
        model.addAttribute("status", status);
        model.addAttribute("size", size);
        model.addAttribute("activeModule", "PAYMENT");
        model.addAttribute("activeTab", "PAYMENT_PAYOUT_JOBS");

        return "admin/payment/admin-payout-jobs";
    }

    @GetMapping("/{id}/events")
    @ResponseBody
    public List<java.util.Map<String, Object>> getPayoutEvents(@PathVariable Long id) {
        return adminPaymentService.getPayoutEvents(id).stream().map(event -> {
            java.util.Map<String, Object> map = new java.util.HashMap<>();
            map.put("id", event.getId());
            map.put("eventType", event.getEventType());
            map.put("rawPayload", event.getRawPayload());
            map.put("createdAt", event.getCreatedAt());
            return map;
        }).collect(java.util.stream.Collectors.toList());
    }

    @PostMapping("/{requestId}/simulate-success")
    public String simulateSuccess(@PathVariable Long requestId, RedirectAttributes ra) {
        try {
            adminPaymentService.simulateWebhookBankSuccess(requestId);
            ra.addFlashAttribute("successMessage", "Simulated bank payout SUCCESS for withdrawal request #" + requestId + "!");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Simulation error: " + e.getMessage());
        }
        return "redirect:/admin/payments/payout-jobs";
    }

    @PostMapping("/{requestId}/simulate-failure")
    public String simulateFailure(@PathVariable Long requestId, 
                                  @RequestParam String reason, 
                                  RedirectAttributes ra) {
        try {
            adminPaymentService.simulateWebhookBankFailure(requestId, reason);
            ra.addFlashAttribute("successMessage", "Simulated bank payout FAILURE for withdrawal request #" + requestId + " (Balance has been refunded).");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Simulation error: " + e.getMessage());
        }
        return "redirect:/admin/payments/payout-jobs";
    }
}
