package sopvn.demo.payment.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.payment.service.AdminPaymentService;
import sopvn.demo.payment.repository.DepositPackageRepository;
import sopvn.demo.promo.repository.PromotionRepository;

@Controller
@RequestMapping("/admin/payments")
public class AdminPaymentViewController {

    @Autowired
    private AdminPaymentService paymentService;

    @Autowired
    private DepositPackageRepository depositPackageRepository;

    @Autowired
    private PromotionRepository promotionRepository;

    // ==========================================
    // 1. ĐƠN NẠP (DEPOSITS)
    // ==========================================
    @GetMapping("/deposits")
    public String viewDeposits(Model model,
                               @RequestParam(required = false) String keyword,
                               @RequestParam(defaultValue = "ALL") String status,
                               @RequestParam(required = false) Long packageId,
                               @RequestParam(required = false) Long promotionId,
                               @RequestParam(defaultValue = "0") int page,
                               @RequestParam(defaultValue = "20") int size) {

        model.addAttribute("depositPage", paymentService.getDeposits(keyword, status, packageId, promotionId,
                PageRequest.of(page, size, Sort.by("createdAt").descending())));
        model.addAttribute("pendingDepositCount", paymentService.getPendingDepositCount());
        model.addAttribute("totalDepositToday", paymentService.getTotalDepositToday());
        model.addAttribute("keyword", keyword);
        model.addAttribute("currentStatus", status);
        model.addAttribute("selectedPackageId", packageId);
        model.addAttribute("selectedPromotionId", promotionId);
        model.addAttribute("packages", depositPackageRepository.findAll());
        model.addAttribute("promotions", promotionRepository.findAll());
        model.addAttribute("activeModule", "PAYMENT");
        model.addAttribute("activeTab", "PAYMENT_DEPOSIT");

        return "admin/payment/payment-deposit";
    }

    @GetMapping("/deposits/reconciliation")
    public String viewDepositsReconciliation(Model model,
                                             @RequestParam(required = false) String keyword,
                                             @RequestParam(defaultValue = "ALL") String status,
                                             @RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "20") int size) {

        model.addAttribute("depositPage", paymentService.getDeposits(keyword, status,
                PageRequest.of(page, size, Sort.by("createdAt").descending())));
        model.addAttribute("pendingDepositCount", paymentService.getPendingDepositCount());
        model.addAttribute("totalDepositToday", paymentService.getTotalDepositToday());
        model.addAttribute("keyword", keyword);
        model.addAttribute("currentStatus", status);
        model.addAttribute("activeModule", "PAYMENT");
        model.addAttribute("activeTab", "PAYMENT_DEPOSIT_RECON");

        return "admin/payment/admin-deposit-reconciliation";
    }


    @PostMapping("/deposits/{id}/sync")
    public String syncDeposit(@PathVariable Long id,
                              @RequestHeader(value = "Referer", required = false) String referer,
                              HttpSession session,
                              RedirectAttributes ra) {
        try {
            // FIX: Lấy adminId từ session thật, không hardcode = 1L
            Long adminId = AuthSession.getUserId(session);
            paymentService.syncDepositManually(id, adminId);
            ra.addFlashAttribute("successMessage", "Synchronization successful! Player has received Chip.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Synchronization error: " + e.getMessage());
        }
        if (referer != null && referer.contains("/reconciliation")) {
            return "redirect:/admin/payments/deposits/reconciliation";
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

        org.springframework.data.domain.Page<sopvn.demo.payment.entity.WithdrawRequestEntity> pageData = paymentService.getWithdraws(keyword, status,
                PageRequest.of(page, size, Sort.by("createdAt").descending()));

        model.addAttribute("withdrawPage", pageData);
        model.addAttribute("riskWarnings", paymentService.calculateRiskWarnings(pageData.getContent()));
        model.addAttribute("pendingReviewCount", paymentService.getPendingWithdrawCount());
        model.addAttribute("keyword", keyword);
        model.addAttribute("currentStatus", status);
        model.addAttribute("activeModule", "PAYMENT");
        model.addAttribute("activeTab", "PAYMENT_WITHDRAW");

        return "admin/payment/payment-withdraw";
    }

    @PostMapping("/withdraws/{id}/approve")
    public String approveWithdraw(@PathVariable Long id,
                                  HttpSession session,
                                  RedirectAttributes ra) {
        try {
            // FIX: Lấy adminId từ session thật, không hardcode = 1L
            Long adminId = AuthSession.getUserId(session);
            paymentService.approveWithdraw(id, adminId);
            ra.addFlashAttribute("successMessage",
                    "Approved withdrawal request #" + id + ". Please perform a manual bank transfer to the player's bank account, then click 'Bank Done'.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Error: " + e.getMessage());
        }
        return "redirect:/admin/payments/withdraws";
    }

    @PostMapping("/withdraws/{id}/reject")
    public String rejectWithdraw(@PathVariable Long id,
                                 @RequestParam String reason,
                                 HttpSession session,
                                 RedirectAttributes ra) {
        try {
            // FIX: Lấy adminId từ session thật, không hardcode = 1L
            Long adminId = AuthSession.getUserId(session);
            paymentService.rejectWithdraw(id, adminId, reason);
            ra.addFlashAttribute("successMessage",
                    "Rejected withdrawal request #" + id + " and refunded chips to the player's wallet.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Error: " + e.getMessage());
        }
        return "redirect:/admin/payments/withdraws";
    }

    @PostMapping("/withdraws/{id}/simulate-bank")
    public String simulateBankSuccess(@PathVariable Long id, RedirectAttributes ra) {
        try {
            paymentService.simulateWebhookBankSuccess(id);
            ra.addFlashAttribute("successMessage",
                    "Confirmed completed! Withdrawal request #" + id + " has been changed to PAID. Held chips have been deducted permanently.");
        } catch (Exception e) {
            e.printStackTrace();
            ra.addFlashAttribute("errorMessage", "Error confirming bank transfer: " + e.getMessage());
        }
        return "redirect:/admin/payments/withdraws?status=ALL";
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
            ra.addFlashAttribute("successMessage", "Payment gateway configuration updated successfully!");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Update error: " + e.getMessage());
        }
        return "redirect:/admin/payments/configs";
    }
}