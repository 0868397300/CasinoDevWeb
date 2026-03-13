package sopvn.demo.admin.controller;

import java.io.IOException;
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
import jakarta.validation.Valid;
import sopvn.demo.admin.dto.BalanceAdjustmentRequest;
import sopvn.demo.admin.service.AdminWalletService;
import sopvn.demo.wallet.entity.BalanceSnapshotEntity;
import sopvn.demo.wallet.entity.WalletHoldEntity;

@Controller
@RequestMapping("/admin/wallets")
public class AdminWalletViewController {

	@Autowired
	private AdminWalletService adminWalletService;

	// 1. Màn hình danh sách
	@GetMapping
	public String viewWalletList(Model model, @RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size, @RequestParam(required = false) String keyword,
			@RequestParam(required = false) String status, @RequestParam(required = false) Long minBalance,
			@RequestParam(required = false) Long maxBalance, @RequestParam(required = false) Boolean hasHeldBalance,
			@RequestParam(defaultValue = "balance_desc") String sort) {

		// 1. Logic Sort (Giữ nguyên code cũ của bạn)
		String[] sortParams = sort.split("_");
		String sortField = "availableBalance";
		Sort.Direction sortDir = Sort.Direction.DESC;

		if (sortParams.length == 2) {
			if ("balance".equals(sortParams[0]))
				sortField = "availableBalance";
			else if ("user".equals(sortParams[0]))
				sortField = "username"; // Lưu ý: entity field là user.username, cần xử lý ở sort nếu JPA k tự hiểu
			else if ("created".equals(sortParams[0]))
				sortField = "createdAt";
			else if ("id".equals(sortParams[0]))
				sortField = "id";

			if ("asc".equalsIgnoreCase(sortParams[1]))
				sortDir = Sort.Direction.ASC;
		}

		// 2. [CẬP NHẬT] Gọi Service với đầy đủ tham số lọc
		model.addAttribute("walletPage", adminWalletService.getWallets(keyword, status, minBalance, maxBalance,
				hasHeldBalance, PageRequest.of(page, size, Sort.by(sortDir, sortField))));

		model.addAttribute("stats", adminWalletService.getWalletStats());

		// 3. Truyền lại tham số (Giữ nguyên code cũ)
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

	// 2. Màn hình chi tiết
	@GetMapping("/{id}")
	public String viewWalletDetail(@PathVariable Long id, Model model, @RequestParam(defaultValue = "0") int page, // [MỚI]
																													// Nhận
																													// page
			@RequestParam(defaultValue = "20") int size) { // [MỚI] Nhận size

		model.addAttribute("wallet", adminWalletService.getWalletDetail(id));

		// [CẬP NHẬT] Truyền pageable vào service thay vì hardcode
		model.addAttribute("ledgerPage", adminWalletService.getWalletLedger(id, PageRequest.of(page, size)));

		model.addAttribute("holds", adminWalletService.getWalletHolds(id));
		model.addAttribute("adjustRequest", new BalanceAdjustmentRequest());
		model.addAttribute("activeModule", "WALLET");
		model.addAttribute("activeTab", "WALLET_LIST");

		return "admin/wallet/wallet-detail";
	}

	// 3. Xử lý Adjust (CẬP NHẬT FIX LỖI: Thêm BindingResult)
	@PostMapping("/{id}/adjust")
	public String handleAdjustment(@PathVariable Long id, @Valid @ModelAttribute BalanceAdjustmentRequest request, // Thêm
																													// @Valid
																													// để
																													// kích
																													// hoạt
																													// validate
			BindingResult bindingResult, // [QUAN TRỌNG] Phải đặt NGAY SAU @ModelAttribute
			RedirectAttributes redirectAttributes) {

		// 1. BẮT LỖI NHẬP LIỆU (Số quá lớn, nhập chữ, bỏ trống...)
		if (bindingResult.hasErrors()) {
			String errorMsg = "Dữ liệu nhập vào không hợp lệ.";

			// Kiểm tra cụ thể xem có phải lỗi do nhập số quá lớn không (TypeMismatch)
			if (bindingResult.getFieldError("amount") != null) {
				if (bindingResult.getFieldError("amount").isBindingFailure()) {
					errorMsg = "Số tiền quá lớn (Vượt quá giới hạn xử lý) hoặc không đúng định dạng số.";
				} else {
					// Lấy message từ annotation @Min, @NotNull trong DTO
					errorMsg = bindingResult.getFieldError("amount").getDefaultMessage();
				}
			} else if (bindingResult.getFieldError("reason") != null) {
				errorMsg = bindingResult.getFieldError("reason").getDefaultMessage();
			}

			redirectAttributes.addFlashAttribute("errorMessage", errorMsg);
			return "redirect:/admin/wallets/" + id;
		}

		// 2. LOGIC NGHIỆP VỤ (Số dư không đủ...)
		try {
			Long fakeAdminId = 1L;
			adminWalletService.adjustBalance(id, request, fakeAdminId);

			// Nếu thành công
			redirectAttributes.addFlashAttribute("successMessage", "Giao dịch thành công!");

		} catch (RuntimeException e) {
			// Bắt lỗi logic (Ví dụ: Số dư không đủ để trừ)
			redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
		}

		return "redirect:/admin/wallets/" + id;
	}

	// =================================================================
	// [CẬP NHẬT] 3. Màn hình ĐỐI SOÁT (Reconciliation) - Đã có Lọc Ngày
	// =================================================================
	@GetMapping("/reconciliation")
	public String viewReconciliation(Model model,
			// [MỚI] Hứng tham số 'date' từ Date Picker
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {

		// Gọi Service (truyền thêm date)
		Page<BalanceSnapshotEntity> snapshots = adminWalletService.getAllSnapshots(date, // Truyền ngày vào
				PageRequest.of(page, size, Sort.by("createdAt").descending()));

		model.addAttribute("snapshotPage", snapshots);

		// Cấu hình Menu Active
		model.addAttribute("activeModule", "WALLET");
		model.addAttribute("activeTab", "WALLET_RECON");

		return "admin/wallet/wallet-reconciliation";
	}

	// =================================================================
	// [CẬP NHẬT] 4. Màn hình QUẢN LÝ TIỀN HOLD (Holds) - Đã có Tổng tiền
	// =================================================================
	@GetMapping("/holds")
    public String viewHolds(Model model,
                            @RequestParam(required = false) String keyword,
                            @RequestParam(required = false) String status, // Tham số từ URL
                            @RequestParam(defaultValue = "0") int page,
                            @RequestParam(defaultValue = "20") int size) {

        // [LOGIC UX CHUYÊN NGHIỆP]
        // 1. Biến effectiveStatus: Dùng để query xuống DB
        // 2. Biến viewStatus: Dùng để highlight nút bấm trên giao diện
        String effectiveStatus = status;
        String viewStatus = status;

        if (status == null || status.isEmpty()) {
            // Case 1: Vào trang lần đầu (không có param) -> Mặc định chỉ hiện HELD
            effectiveStatus = "HELD";
            viewStatus = "HELD"; // Để highlight nút "Đang giữ"
        } else if ("ALL".equals(status)) {
            // Case 2: Người dùng bấm nút "Tất cả" -> Không lọc status
            effectiveStatus = null; // null để Service lấy tất cả
            viewStatus = "ALL";     // Để highlight nút "Tất cả"
        }

        // Gọi Service
        Page<WalletHoldEntity> holds = adminWalletService.getAllHolds(
            keyword, 
            effectiveStatus, // Dùng status đã xử lý
            PageRequest.of(page, size, Sort.by("createdAt").descending())
        );
        
        model.addAttribute("holdPage", holds);
        model.addAttribute("totalHeldAmount", adminWalletService.getTotalHeldAmount());
        
        // Truyền lại ra View
        model.addAttribute("keyword", keyword); 
        model.addAttribute("currentStatus", viewStatus); // [MỚI] Dùng biến này để active nút

        model.addAttribute("activeModule", "WALLET");
        model.addAttribute("activeTab", "WALLET_HOLDS");
        
        return "admin/wallet/wallet-holds";
    }
	
	// [CẬP NHẬT] Xử lý nút bấm Release (Hỗ trợ Redirect linh hoạt)
    @PostMapping("/holds/{id}/release")
    public String releaseHold(@PathVariable Long id,
                              // [MỚI] Nhận tham số URL muốn quay về
                              @RequestParam(required = false) String returnUrl, 
                              RedirectAttributes redirectAttributes) {
        try {
            Long fakeAdminId = 1L; 
            adminWalletService.releaseHoldManually(id, fakeAdminId, "Admin release thủ công");
            
            redirectAttributes.addFlashAttribute("successMessage", "Đã giải phóng khoản tiền giữ thành công!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Lỗi: " + e.getMessage());
        }
        
        // [LOGIC MỚI] Nếu có returnUrl thì quay về đó, không thì về danh sách holds
        if (returnUrl != null && !returnUrl.isEmpty()) {
            return "redirect:" + returnUrl;
        }
        return "redirect:/admin/wallets/holds";
    }
	
	// [ENDPOINT 1] Tải file Excel
    @GetMapping("/reconciliation/export")
    public void exportExcel(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                            HttpServletResponse response) throws IOException {
        adminWalletService.exportSnapshotsToExcel(response, date);
    }

    // [ENDPOINT 2] Chạy Snapshot thủ công
    @PostMapping("/reconciliation/trigger")
    public String triggerSnapshot(RedirectAttributes redirectAttributes) {
        try {
            adminWalletService.triggerManualSnapshot();
            redirectAttributes.addFlashAttribute("successMessage", "Đã chạy Snapshot thủ công thành công!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Lỗi khi chạy Snapshot: " + e.getMessage());
        }
        return "redirect:/admin/wallets/reconciliation";
    }
    
 // [ENDPOINT MỚI] Xuất Excel Lịch sử giao dịch ví
    @GetMapping("/{id}/ledger/export")
    public void exportWalletLedger(@PathVariable Long id, HttpServletResponse response) throws IOException {
        adminWalletService.exportLedgerToExcel(response, id);
    }
}