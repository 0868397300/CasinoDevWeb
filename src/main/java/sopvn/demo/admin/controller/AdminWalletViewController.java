package sopvn.demo.admin.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import sopvn.demo.admin.dto.BalanceAdjustmentRequest;
import sopvn.demo.admin.service.AdminWalletService;

@Controller
@RequestMapping("/admin/wallets")
public class AdminWalletViewController {

    @Autowired
    private AdminWalletService adminWalletService;

    // 1. Màn hình danh sách
    @GetMapping
    public String viewWalletList(Model model, @RequestParam(defaultValue = "0") int page) {
        model.addAttribute("walletPage", adminWalletService.getWallets(null, PageRequest.of(page, 20)));
        
        // [MỚI] Đánh dấu để Sidebar biết đang ở menu Wallet
        model.addAttribute("activeModule", "WALLET");
        
        // Đường dẫn này phải khớp với file: templates/admin/wallet/wallet-list.html
        return "admin/wallet/wallet-list"; 
    }

    // 2. Màn hình chi tiết
    @GetMapping("/{id}")
    public String viewWalletDetail(@PathVariable Long id, Model model) {
        model.addAttribute("wallet", adminWalletService.getWalletDetail(id));
        model.addAttribute("ledgerPage", adminWalletService.getWalletLedger(id, PageRequest.of(0, 50)));
        model.addAttribute("holds", adminWalletService.getWalletHolds(id));
        model.addAttribute("adjustRequest", new BalanceAdjustmentRequest());
        
        // [MỚI] Vẫn đang ở module Wallet
        model.addAttribute("activeModule", "WALLET");

        return "admin/wallet/wallet-detail";
    }

    // 3. Xử lý Adjust (Giữ nguyên, không đổi)
    @PostMapping("/{id}/adjust")
    public String handleAdjustment(@PathVariable Long id, @ModelAttribute BalanceAdjustmentRequest request) {
        Long fakeAdminId = 1L; 
        adminWalletService.adjustBalance(id, request, fakeAdminId);
        return "redirect:/admin/wallets/" + id;
    }
}