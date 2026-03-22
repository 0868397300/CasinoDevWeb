package sopvn.demo.wallet.controller;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import sopvn.demo.auth.session.AuthSession;
import sopvn.demo.wallet.dto.BalanceAdjustmentRequest;
import sopvn.demo.wallet.dto.WalletHoldDto;
import sopvn.demo.wallet.dto.WalletLedgerDto;
import sopvn.demo.wallet.dto.WalletSummaryDto;
import sopvn.demo.wallet.service.AdminWalletService;

@RestController
@RequestMapping("/api/admin/wallets")
@RequiredArgsConstructor
public class AdminWalletController {

    @Autowired
    private AdminWalletService adminWalletService;

    // 1. Lấy danh sách ví
    @GetMapping
    public ResponseEntity<Page<WalletSummaryDto>> getWallets(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long minBalance,
            @RequestParam(required = false) Long maxBalance,
            @RequestParam(required = false) Boolean hasHeldBalance,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "availableBalance") String sort) {

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, sort));
        return ResponseEntity.ok(adminWalletService.getWallets(keyword, status, minBalance, maxBalance, hasHeldBalance, pageable));
    }

    // 2. Lấy chi tiết ví
    @GetMapping("/{id}")
    public ResponseEntity<WalletSummaryDto> getWalletDetail(@PathVariable Long id) {
        return ResponseEntity.ok(adminWalletService.getWalletDetail(id));
    }

    // 3. Admin chỉnh sửa số dư
    @PostMapping("/{id}/adjust")
    public ResponseEntity<String> adjustBalance(
            @PathVariable Long id,
            @RequestBody @Valid BalanceAdjustmentRequest request,
            HttpSession session) {  // FIX: inject session thay vì hardcode fakeAdminId = 1L

        // FIX: Lấy adminId từ session thật
        Long adminId = AuthSession.getUserId(session);
        adminWalletService.adjustBalance(id, request, adminId);
        return ResponseEntity.ok("Balance adjusted successfully");
    }

    // 4. Lịch sử giao dịch của 1 ví
    @GetMapping("/{id}/ledger")
    public ResponseEntity<Page<WalletLedgerDto>> getWalletLedger(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(adminWalletService.getWalletLedger(id, pageable));
    }

    // 5. Danh sách tiền bị giữ
    @GetMapping("/{id}/holds")
    public ResponseEntity<List<WalletHoldDto>> getWalletHolds(@PathVariable Long id) {
        return ResponseEntity.ok(adminWalletService.getWalletHolds(id));
    }
}