package sopvn.demo.admin.controller;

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
import sopvn.demo.admin.dto.BalanceAdjustmentRequest;
import sopvn.demo.admin.dto.WalletHoldDto;
import sopvn.demo.admin.dto.WalletLedgerDto;
import sopvn.demo.admin.dto.WalletSummaryDto;
import sopvn.demo.admin.service.AdminWalletService;

@RestController
@RequestMapping("/api/admin/wallets")
@RequiredArgsConstructor
// @PreAuthorize("hasRole('ADMIN')") // Bạn sẽ bật cái này khi cấu hình Security
public class AdminWalletController {

    @Autowired
    private AdminWalletService adminWalletService;

    // 1. Lấy danh sách ví (search + pagination + filter)
    @GetMapping
    public ResponseEntity<Page<WalletSummaryDto>> getWallets(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,      // [MỚI] Filter theo trạng thái
            @RequestParam(required = false) Long minBalance,    // [MỚI] Filter min
            @RequestParam(required = false) Long maxBalance,    // [MỚI] Filter max
            @RequestParam(required = false) Boolean hasHeldBalance,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "availableBalance") String sort) {
        
        // Tạo Pageable với Sort
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, sort));
        
        // Gọi Service với đầy đủ tham số mới
        return ResponseEntity.ok(adminWalletService.getWallets(keyword, status, minBalance, maxBalance, hasHeldBalance, pageable));
    }

    // 2. Lấy chi tiết ví
    @GetMapping("/{id}")
    public ResponseEntity<WalletSummaryDto> getWalletDetail(@PathVariable Long id) {
        return ResponseEntity.ok(adminWalletService.getWalletDetail(id));
    }

    // 3. Admin chỉnh sửa số dư (Cộng/Trừ tiền)
    @PostMapping("/{id}/adjust")
    public ResponseEntity<String> adjustBalance(
            @PathVariable Long id,
            @RequestBody @Valid BalanceAdjustmentRequest request) {
        
        // TODO: Lấy Admin ID từ SecurityContext (Token)
        // Hiện tại giả lập adminId = 1
        Long fakeAdminId = 1L; 

        adminWalletService.adjustBalance(id, request, fakeAdminId);
        return ResponseEntity.ok("Balance adjusted successfully");
    }
    
    // --- API MỚI: Xem lịch sử giao dịch của 1 ví ---
    // GET /api/admin/wallets/{id}/ledger?page=0&size=20
    @GetMapping("/{id}/ledger")
    public ResponseEntity<Page<WalletLedgerDto>> getWalletLedger(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(adminWalletService.getWalletLedger(id, pageable));
    }

    // --- API MỚI: Xem danh sách tiền bị giữ ---
    // GET /api/admin/wallets/{id}/holds
    @GetMapping("/{id}/holds")
    public ResponseEntity<List<WalletHoldDto>> getWalletHolds(@PathVariable Long id) {
        return ResponseEntity.ok(adminWalletService.getWalletHolds(id));
    }
}