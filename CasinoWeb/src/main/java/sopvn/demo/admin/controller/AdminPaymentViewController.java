package sopvn.demo.admin.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import sopvn.demo.admin.service.AdminPaymentService;

@Controller
@RequestMapping("/admin/payments")
public class AdminPaymentViewController {

    @Autowired
    private AdminPaymentService paymentService;

    // ==========================================
    // 1. ĐƠN NẠP (DEPOSITS)
    // ==========================================
    @GetMapping("/deposits")
    public String viewDeposits(Model model,
                               @RequestParam(required = false) String keyword,
                               @RequestParam(defaultValue = "ALL") String status,
                               @RequestParam(defaultValue = "0") int page,
                               @RequestParam(defaultValue = "20") int size) {

        model.addAttribute("depositPage", paymentService.getDeposits(keyword, status, PageRequest.of(page, size, Sort.by("createdAt").descending())));
        model.addAttribute("pendingDepositCount", paymentService.getPendingDepositCount());
        model.addAttribute("totalDepositToday", paymentService.getTotalDepositToday());
        
        model.addAttribute("keyword", keyword);
        model.addAttribute("currentStatus", status);
        model.addAttribute("activeModule", "PAYMENT");
        model.addAttribute("activeTab", "PAYMENT_DEPOSIT");

        return "admin/payment/payment-deposit";
    }

    @PostMapping("/deposits/{id}/sync")
    public String syncDeposit(@PathVariable Long id, RedirectAttributes ra) {
        try {
            Long fakeAdminId = 1L;
            paymentService.syncDepositManually(id, fakeAdminId);
            ra.addFlashAttribute("successMessage", "Đồng bộ trạng thái giao dịch thành công. Khách đã nhận được Chip!");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Lỗi đồng bộ: " + e.getMessage());
        }
        return "redirect:/admin/payments/deposits";
    }

    // ==========================================
    // 2. LỆNH RÚT (WITHDRAWS)
    // ==========================================
    @GetMapping("/withdraws")
    public String viewWithdraws(Model model,
                                @RequestParam(required = false) String keyword,
                                @RequestParam(defaultValue = "PENDING_REVIEW") String status,
                                @RequestParam(defaultValue = "0") int page,
                                @RequestParam(defaultValue = "20") int size) {

        model.addAttribute("withdrawPage", paymentService.getWithdraws(keyword, status, PageRequest.of(page, size, Sort.by("createdAt").descending())));
        model.addAttribute("pendingReviewCount", paymentService.getPendingWithdrawCount());
        
        model.addAttribute("keyword", keyword);
        model.addAttribute("currentStatus", status);
        model.addAttribute("activeModule", "PAYMENT");
        model.addAttribute("activeTab", "PAYMENT_WITHDRAW");

        return "admin/payment/payment-withdraw";
    }

    @PostMapping("/withdraws/{id}/approve")
    public String approveWithdraw(@PathVariable Long id, RedirectAttributes ra) {
        try {
            paymentService.approveWithdraw(id, 1L);
            ra.addFlashAttribute("successMessage", "Đã duyệt lệnh rút #" + id + ". Đang đẩy sang Gateway xử lý.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Lỗi: " + e.getMessage());
        }
        return "redirect:/admin/payments/withdraws";
    }

    @PostMapping("/withdraws/{id}/reject")
    public String rejectWithdraw(@PathVariable Long id, @RequestParam String reason, RedirectAttributes ra) {
        try {
            paymentService.rejectWithdraw(id, 1L, reason);
            ra.addFlashAttribute("successMessage", "Đã từ chối lệnh rút #" + id + " và hoàn lại tiền vào ví khách.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Lỗi: " + e.getMessage());
        }
        return "redirect:/admin/payments/withdraws";
    }
    
    // ==========================================
    // 3. CẤU HÌNH CỔNG (PAYMENT CONFIGS)
    // ==========================================
    @GetMapping("/configs")
    public String viewConfigs(Model model) {
        model.addAttribute("configs", paymentService.getAllConfigs());
        model.addAttribute("activeModule", "PAYMENT");
        model.addAttribute("activeTab", "PAYMENT_CONFIG");
        return "admin/payment/payment-config";
    }

    @PostMapping("/configs/{id}/update")
    public String updateConfig(@PathVariable Long id,
                               @RequestParam String merchantCode,
                               @RequestParam String secret,
                               @RequestParam String returnUrl,
                               @RequestParam String ipnUrl,
                               @RequestParam String mode,
                               RedirectAttributes ra) {
        try {
            paymentService.updateConfig(id, merchantCode, secret, returnUrl, ipnUrl, mode);
            ra.addFlashAttribute("successMessage", "Cập nhật cấu hình cổng thanh toán thành công!");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Lỗi cập nhật: " + e.getMessage());
        }
        return "redirect:/admin/payments/configs";
    }
}