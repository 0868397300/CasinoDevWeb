package sopvn.demo.wallet.controller;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import java.time.LocalDate;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.wallet.dto.BalanceAdjustmentRequest;
import sopvn.demo.wallet.dto.BalanceSnapshotDto;
import sopvn.demo.wallet.entity.WalletHoldEntity;
import sopvn.demo.wallet.service.AdminWalletService;

@Controller
@RequestMapping("/admin/wallets")
public class AdminWalletViewController {

    @Autowired
    private AdminWalletService adminWalletService;

    // 1. Danh sách ví
    @GetMapping
    public String viewWalletList(Model model,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long minBalance,
            @RequestParam(required = false) Long maxBalance,
            @RequestParam(required = false) Boolean hasHeldBalance,
            @RequestParam(defaultValue = "id_desc") String sort) {

        String[] sortParams = sort.split("_");
        String sortField = "availableBalance";
        Sort.Direction sortDir = Sort.Direction.DESC;

        if (sortParams.length == 2) {
            if ("balance".equals(sortParams[0]))      sortField = "availableBalance";
            else if ("id".equals(sortParams[0]))      sortField = "id";
            else if ("created".equals(sortParams[0])) sortField = "createdAt";

            if ("asc".equalsIgnoreCase(sortParams[1])) sortDir = Sort.Direction.ASC;
        }

        model.addAttribute("walletPage", adminWalletService.getWallets(keyword, status, minBalance, maxBalance,
                hasHeldBalance, PageRequest.of(page, size, Sort.by(sortDir, sortField))));
        model.addAttribute("stats", adminWalletService.getWalletStats());
        model.addAttribute("keyword", keyword);
        model.addAttribute("status", status);
        model.addAttribute("minBalance", minBalance);
        model.addAttribute("maxBalance", maxBalance);
        model.addAttribute("hasHeldBalance", hasHeldBalance);
        model.addAttribute("sort", sort);
        model.addAttribute("size", size);
        model.addAttribute("activeModule", "WALLET");
        model.addAttribute("activeTab", "WALLET_LIST");

        return "admin/wallet/wallet-list";
    }

    // 2. Chi tiết ví theo walletId
    @GetMapping("/{id}")
    public String viewWalletDetail(@PathVariable Long id, Model model,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        model.addAttribute("wallet", adminWalletService.getWalletDetail(id));
        model.addAttribute("ledgerPage", adminWalletService.getWalletLedger(id, PageRequest.of(page, size, Sort.by("createdAt").descending())));
        model.addAttribute("holds", adminWalletService.getWalletHolds(id));
        model.addAttribute("adjustRequest", new BalanceAdjustmentRequest());
        model.addAttribute("activeModule", "WALLET");
        model.addAttribute("activeTab", "WALLET_LIST");

        return "admin/wallet/wallet-detail";
    }

    /**
     * FIX: Trang Deposit chỉ biết user.id, không biết wallet.id.
     * Endpoint này lookup wallet theo userId rồi redirect đúng vào /admin/wallets/{walletId}.
     * Tránh trường hợp user.id ≠ wallet.id do 2 bảng có sequence riêng.
     */
    @GetMapping("/by-user/{userId}")
    public String redirectToWalletByUser(@PathVariable Long userId, RedirectAttributes ra) {
        try {
            var wallet = adminWalletService.getWalletByUserId(userId);
            return "redirect:/admin/wallets/" + wallet.getWalletId();
        } catch (Exception e) {
            ra.addFlashAttribute("errorMessage", "Wallet not found for user #" + userId);
            return "redirect:/admin/wallets";
        }
    }

    // 3. Handle Balance Adjustment
    @PostMapping("/{id}/adjust")
    public String handleAdjustment(@PathVariable Long id,
            @Valid @ModelAttribute BalanceAdjustmentRequest request,
            BindingResult bindingResult,
            HttpSession session,  // FIX: dùng session thật thay vì fakeAdminId = 1L
            RedirectAttributes redirectAttributes) {

        if (bindingResult.hasErrors()) {
            String errorMsg = "Invalid input data.";
            if (bindingResult.getFieldError("amount") != null) {
                errorMsg = bindingResult.getFieldError("amount").isBindingFailure()
                        ? "Amount is too large or invalid number format."
                        : bindingResult.getFieldError("amount").getDefaultMessage();
            } else if (bindingResult.getFieldError("reason") != null) {
                errorMsg = bindingResult.getFieldError("reason").getDefaultMessage();
            }
            redirectAttributes.addFlashAttribute("errorMessage", errorMsg);
            return "redirect:/admin/wallets/" + id;
        }

        try {
            // FIX: Lấy adminId từ session thật, không hardcode = 1L
            Long adminId = AuthSession.getUserId(session);
            adminWalletService.adjustBalance(id, request, adminId);
            redirectAttributes.addFlashAttribute("successMessage", "Transaction completed successfully!");
        } catch (RuntimeException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }

        return "redirect:/admin/wallets/" + id;
    }

    // 4. Đối soát (Reconciliation)
    @GetMapping("/reconciliation")
    public String viewReconciliation(Model model,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Page<BalanceSnapshotDto> snapshots = adminWalletService.getAllSnapshots(date,
                PageRequest.of(page, size, Sort.by("createdAt").descending()));

        model.addAttribute("snapshotPage", snapshots);
        model.addAttribute("size", size);
        model.addAttribute("activeModule", "WALLET");
        model.addAttribute("activeTab", "WALLET_RECON");

        return "admin/wallet/wallet-reconciliation";
    }

    // 5. Quản lý Hold
    @GetMapping("/holds")
    public String viewHolds(Model model,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String holdType,
            @RequestParam(required = false) String refType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        String effectiveStatus = status;
        String viewStatus = status;

        if (status == null || status.isEmpty()) {
            effectiveStatus = "HELD";
            viewStatus = "HELD";
        } else if ("ALL".equals(status)) {
            effectiveStatus = null;
            viewStatus = "ALL";
        }

        String effectiveHoldType = (holdType != null && !holdType.isBlank()) ? holdType.trim() : null;
        String effectiveRefType = (refType != null && !refType.isBlank()) ? refType.trim() : null;

        Page<WalletHoldEntity> holds = adminWalletService.getAllHolds(
                keyword, effectiveStatus, effectiveHoldType, effectiveRefType,
                PageRequest.of(page, size, Sort.by("createdAt").descending()));

        model.addAttribute("holdPage", holds);
        model.addAttribute("totalHeldAmount", adminWalletService.getTotalHeldAmount());
        model.addAttribute("keyword", keyword);
        model.addAttribute("currentStatus", viewStatus);
        model.addAttribute("holdType", holdType);
        model.addAttribute("refType", refType);
        model.addAttribute("activeModule", "WALLET");
        model.addAttribute("activeTab", "WALLET_HOLDS");

        return "admin/wallet/wallet-holds";
    }

    // 6. Manual Release Hold
    @PostMapping("/holds/{id}/release")
    public String releaseHold(@PathVariable Long id,
            @RequestParam(required = false) String reason,
            @RequestParam(required = false) String returnUrl,
            HttpSession session,
            RedirectAttributes redirectAttributes) {
        try {
            Long adminId = AuthSession.getUserId(session);
            String cleanReason = (reason != null && !reason.trim().isEmpty()) 
                    ? reason.trim() 
                    : "Admin released held balance";
            adminWalletService.releaseHoldManually(id, adminId, cleanReason);
            redirectAttributes.addFlashAttribute("successMessage", "Held balance released successfully!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Error: " + e.getMessage());
        }

        if (returnUrl != null && !returnUrl.isEmpty()) {
            return "redirect:" + returnUrl;
        }
        return "redirect:/admin/wallets/holds";
    }

    // 6.5. Manual Hold (Freeze) Balance
    @PostMapping("/holds/create")
    public String createManualHold(@RequestParam Long userId,
                                   @RequestParam long amount,
                                   @RequestParam String reason,
                                   HttpSession session,
                                   RedirectAttributes redirectAttributes) {
        try {
            Long adminId = AuthSession.getUserId(session);
            adminWalletService.holdBalanceManually(userId, amount, reason, adminId);
            redirectAttributes.addFlashAttribute("successMessage", "Successfully froze " + amount + " CHIP for user!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Freeze error: " + e.getMessage());
        }
        return "redirect:/admin/wallets/holds";
    }


    // 7. Export Reconciliation Excel
    @GetMapping("/reconciliation/export")
    public void exportExcel(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            HttpServletResponse response) throws IOException {
        adminWalletService.exportSnapshotsToExcel(response, date);
    }

    // 8. Trigger Manual Snapshot
    @PostMapping("/reconciliation/trigger")
    public String triggerSnapshot(RedirectAttributes redirectAttributes) {
        try {
            adminWalletService.triggerManualSnapshot();
            redirectAttributes.addFlashAttribute("successMessage", "Manual snapshot executed successfully!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Snapshot execution error: " + e.getMessage());
        }
        return "redirect:/admin/wallets/reconciliation";
    }

    // 9. Export Ledger Excel
    @GetMapping("/{id}/ledger/export")
    public void exportWalletLedger(@PathVariable Long id, HttpServletResponse response) throws IOException {
        adminWalletService.exportLedgerToExcel(response, id);
    }
}