package sopvn.demo.admin.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import sopvn.demo.admin.dto.*;
import sopvn.demo.admin.entity.AdminActionEntity;
import sopvn.demo.admin.repository.AdminActionRepository;
import sopvn.demo.core.entity.UserEntity;
import sopvn.demo.core.repository.UserRepository;
import sopvn.demo.wallet.entity.*;
import sopvn.demo.wallet.repository.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

@Service
public class AdminWalletService {
	private static final Logger log = LoggerFactory.getLogger(AdminWalletService.class);

	@Autowired
	private WalletRepository walletRepository;
	@Autowired
	private WalletLedgerEntryRepository ledgerRepository;
	@Autowired
	private AdminActionRepository adminActionRepository;
	@Autowired
	private UserRepository userRepository; // Để lấy info admin thực hiện
	@Autowired
	private WalletHoldRepository walletHoldRepository;
	// [MỚI] Inject thêm repository snapshot
	@Autowired
	private WalletBalanceSnapshotRepository snapshotRepository;

	// [THÊM] Constructor thủ công (Thay cho @RequiredArgsConstructor)
	public AdminWalletService() {
	}

	// 1. Lấy danh sách ví (có phân trang & tìm kiếm)
	public Page<WalletSummaryDto> getWallets(String keyword, String status, Long minBalance, Long maxBalance,
			Boolean hasHeldBalance, Pageable pageable) {
		Page<WalletEntity> wallets = walletRepository.searchWallets(keyword, status, minBalance, maxBalance,
				hasHeldBalance, pageable);
		return wallets.map(this::mapToDto);
	}

	// 2. Lấy chi tiết 1 ví
	public WalletSummaryDto getWalletDetail(Long walletId) {
		WalletEntity wallet = walletRepository.findById(walletId)
				.orElseThrow(() -> new RuntimeException("Wallet not found"));
		return mapToDto(wallet);
	}

	// 3. Adjust Balance (Đã thêm Retry + Idempotency)
	@Transactional(rollbackFor = Exception.class)
	@Retryable(retryFor = {
			ObjectOptimisticLockingFailureException.class }, maxAttempts = 3, backoff = @Backoff(delay = 100))
	public void adjustBalance(Long walletId, BalanceAdjustmentRequest request, Long adminId) {

		// 1. Idempotency Key (Chống trùng lặp)
		String idempotencyKey = request.getTransactionId();
		if (!StringUtils.hasText(idempotencyKey)) {
			// Nếu Client quên gửi, Server tự sinh (nhưng log warning nếu cần)
			idempotencyKey = "ADMIN_ADJ_" + UUID.randomUUID().toString();
		}

		// 2. Logic nghiệp vụ
		WalletEntity wallet = walletRepository.findById(walletId)
				.orElseThrow(() -> new RuntimeException("Wallet not found"));
		UserEntity adminUser = userRepository.findById(adminId)
				.orElseThrow(() -> new RuntimeException("Admin user not found"));

		long amount = request.getAmount();
		String direction = request.getType().toUpperCase();

		if ("CREDIT".equals(direction)) {
			wallet.setAvailableBalance(wallet.getAvailableBalance() + amount);
			wallet.setLifetimeEarned(wallet.getLifetimeEarned() + amount);
		} else if ("DEBIT".equals(direction)) {
			if (wallet.getAvailableBalance() < amount) {
				throw new RuntimeException("Số dư không đủ để trừ.");
			}
			wallet.setAvailableBalance(wallet.getAvailableBalance() - amount);
		} else {
			throw new RuntimeException("Invalid adjustment type");
		}

		walletRepository.save(wallet);

		// 3. Ghi Ledger
		try {
			WalletLedgerEntryEntity ledger = new WalletLedgerEntryEntity();
			ledger.setWallet(wallet);
			ledger.setType("ADMIN_ADJUSTMENT");
			ledger.setDirection(direction);
			ledger.setAmount(amount);
			ledger.setRefType("ADMIN_ACTION");
			ledger.setRefId(adminId);
			ledger.setIdempotencyKey(idempotencyKey);
			ledger.setCreatedAt(LocalDateTime.now());

			ledgerRepository.save(ledger);
		} catch (DataIntegrityViolationException e) {
			throw new RuntimeException("Giao dịch bị từ chối do trùng lặp (Idempotency check failed).");
		}

		// 4. Audit Log
		AdminActionEntity actionLog = new AdminActionEntity();
		actionLog.setAdminUser(adminUser);
		actionLog.setActionType("ADJUST_BALANCE");
		actionLog.setTargetType("WALLET");
		actionLog.setTargetId(walletId);
		actionLog.setReason(request.getReason() + " | TxId: " + idempotencyKey);
		actionLog.setCreatedAt(LocalDateTime.now());
		adminActionRepository.save(actionLog);
	}

	// --- JOB SNAPSHOT HÀNG NGÀY ---
    // Chạy lúc 00:00:00 -> Chốt sổ cho ngày HÔM QUA
    @Scheduled(cron = "0 0 0 * * ?")
    @Transactional
    public void createDailySnapshots() {
        log.info("Job: Bắt đầu chốt sổ tự động cho ngày hôm qua...");
        // Job tự động luôn chốt cho ngày hôm qua
        processSnapshotsForDate(LocalDate.now().minusDays(1)); 
        log.info("Job: Hoàn tất chốt sổ.");
    }

    // --- TRIGGER THỦ CÔNG ---
    // Admin bấm nút -> Chốt sổ cho ngày HÔM NAY (Thời điểm hiện tại)
    @Transactional
    public void triggerManualSnapshot() {
        log.info("Manual: Admin kích hoạt chốt sổ thủ công cho hôm nay...");
        // Chụp ngay tại thời điểm hiện tại
        processSnapshotsForDate(LocalDate.now()); 
    }

 // 3. HÀM CỐT LÕI: Xử lý logic Ghi đè (Upsert)
    private void processSnapshotsForDate(LocalDate asOfDate) {
        int page = 0;
        int size = 1000; 
        Page<WalletEntity> walletPage;

        do {
            walletPage = walletRepository.findAll(PageRequest.of(page, size));
            for (WalletEntity wallet : walletPage.getContent()) {
                
                // [QUAN TRỌNG] Tìm bản ghi cũ. Nếu có thì LẤY RA, nếu chưa có thì TẠO MỚI.
                BalanceSnapshotEntity snapshot = snapshotRepository
                        .findByWalletIdAndAsOfDate(wallet.getId(), asOfDate)
                        .orElse(new BalanceSnapshotEntity()); 

                // Cập nhật thông tin (Dù là cũ hay mới đều set lại giá trị mới nhất)
                snapshot.setWallet(wallet);
                snapshot.setAsOfDate(asOfDate);
                snapshot.setAvailableBalance(wallet.getAvailableBalance());
                snapshot.setHeldBalance(wallet.getHeldBalance());
                
                // Luôn cập nhật thời gian created/updated để biết lần cuối chạy là lúc nào
                snapshot.setCreatedAt(LocalDateTime.now()); 

                // Lưu vào DB (JPA tự hiểu: có ID thì Update, chưa có ID thì Insert)
                snapshotRepository.save(snapshot);
            }
            page++;
        } while (walletPage.hasNext());
    }

	// --- CHỨC NĂNG 4: Lấy lịch sử giao dịch (Ledger) ---
	public Page<WalletLedgerDto> getWalletLedger(Long walletId, Pageable pageable) {
		// Kiểm tra ví có tồn tại không
		if (!walletRepository.existsById(walletId)) {
			throw new RuntimeException("Wallet not found");
		}

		Page<WalletLedgerEntryEntity> entries = ledgerRepository.findByWalletIdOrderByCreatedAtDesc(walletId, pageable);

		// Convert Entity -> DTO
		return entries.map(this::mapToLedgerDto);
	}
	
	// [TÍNH NĂNG MỚI] Xuất lịch sử giao dịch của 1 ví ra Excel
    public void exportLedgerToExcel(HttpServletResponse response, Long walletId) throws IOException {
        // 1. Lấy toàn bộ lịch sử (Không phân trang)
        // Lưu ý: Cần đảm bảo Repository có hàm này hoặc dùng findAll rồi filter
        // Tốt nhất là dùng: ledgerRepository.findByWalletIdOrderByCreatedAtDesc(walletId);
        // Nhưng hàm trong Repo hiện tại đang trả về Page. 
        // -> Ta ép kiểu Pageable.unpaged() để lấy hết.
        
        List<WalletLedgerEntryEntity> entries = ledgerRepository.findByWalletIdOrderByCreatedAtDesc(
                walletId, Pageable.unpaged()
        ).getContent();

        // 2. Setup File Excel
        Workbook workbook = new XSSFWorkbook();
        Sheet sheet = workbook.createSheet("Lich_su_Giao_dich");

        // Header
        Row headerRow = sheet.createRow(0);
        String[] columns = {"Time", "Type", "Amount", "Direction", "Ref Type", "Ref ID", "Tx ID (Idempotency)"};
        
        CellStyle headerStyle = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(true);
        headerStyle.setFont(font);

        for (int i = 0; i < columns.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(columns[i]);
            cell.setCellStyle(headerStyle);
        }

        // Data
        int rowNum = 1;
        for (WalletLedgerEntryEntity item : entries) {
            Row row = sheet.createRow(rowNum++);
            
            row.createCell(0).setCellValue(item.getCreatedAt().toString());
            row.createCell(1).setCellValue(item.getType());
            row.createCell(2).setCellValue(item.getAmount());
            row.createCell(3).setCellValue(item.getDirection()); // CREDIT/DEBIT
            row.createCell(4).setCellValue(item.getRefType());
            row.createCell(5).setCellValue(item.getRefId() != null ? item.getRefId().toString() : "");
            row.createCell(6).setCellValue(item.getIdempotencyKey());
        }

        // Auto size
        for (int i = 0; i < columns.length; i++) {
            sheet.autoSizeColumn(i);
        }

        // 3. Response
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        String fileName = "Ledger_Wallet_" + walletId + "_" + LocalDate.now() + ".xlsx";
        response.setHeader("Content-Disposition", "attachment; filename=" + fileName);

        workbook.write(response.getOutputStream());
        workbook.close();
    }

	// --- CHỨC NĂNG 5: Lấy danh sách tiền bị giữ (Holds) ---
	public List<WalletHoldDto> getWalletHolds(Long walletId) {
		if (!walletRepository.existsById(walletId)) {
			throw new RuntimeException("Wallet not found");
		}

		List<WalletHoldEntity> holds = walletHoldRepository.findByWalletIdOrderByCreatedAtDesc(walletId);

		// Convert Entity -> DTO (Dùng Stream cho gọn)
		return holds.stream().map(this::mapToHoldDto).collect(Collectors.toList());
	}

	public Map<String, Long> getWalletStats() {
		Map<String, Long> stats = new HashMap<>();
		Long totalAvailable = walletRepository.sumTotalAvailable();
		Long totalHeld = walletRepository.sumTotalHeld();

		stats.put("totalAvailable", totalAvailable != null ? totalAvailable : 0L);
		stats.put("totalHeld", totalHeld != null ? totalHeld : 0L);
		// Giả sử tổng user active (count)
		stats.put("totalWallets", walletRepository.count());
		return stats;
	}

	// [THÊM MỚI] Lấy danh sách Snapshot (Phân trang)
	public Page<BalanceSnapshotEntity> getAllSnapshots(LocalDate date, Pageable pageable) {
		if (date != null) {
			// Nếu có ngày -> Gọi hàm tìm theo ngày
			return snapshotRepository.findByAsOfDate(date, pageable);
		}
		// Nếu không có ngày -> Lấy tất cả (Mặc định)
		return snapshotRepository.findAll(pageable);
	}

	// [THÊM MỚI] Hàm lấy tổng tiền đang Hold (cho Card thống kê)
	public Long getTotalHeldAmount() {
        // Cũ: return walletRepository.sumTotalHeld(); -> Bỏ cái này vì nó lấy từ bảng Wallet
        
        // Mới: Lấy từ bảng WalletHold
        Long total = walletHoldRepository.sumTotalActiveHolds();
        return total != null ? total : 0L;
    }
	
	// [CẬP NHẬT] Thêm tham số keyword
    public Page<WalletHoldEntity> getAllHolds(String keyword, String status, Pageable pageable) {
        // Gọi hàm search mới trong Repository
        return walletHoldRepository.searchHolds(keyword, status, pageable);
    }
	
	// [CHỨC NĂNG MỚI] Admin nhả tiền Hold thủ công (Hoàn tiền về ví khả dụng)
    @Transactional
    public void releaseHoldManually(Long holdId, Long adminId, String reason) {
        // 1. Tìm khoản Hold
        WalletHoldEntity hold = walletHoldRepository.findById(holdId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy khoản Hold này"));

        // 2. Validate trạng thái
        if ("RELEASED".equals(hold.getStatus())) {
            throw new RuntimeException("Khoản hold này đã được nhả trước đó rồi!");
        }

        WalletEntity wallet = hold.getWallet();

        // 3. Cập nhật Ví (Trả tiền từ Held -> Available)
        // Lưu ý: Chỉ trả lại đúng số tiền đã hold
        long amount = hold.getAmount();
        
        if (wallet.getHeldBalance() < amount) {
             // Trường hợp hy hữu: Số dư hold thực tế nhỏ hơn số tiền định nhả (Lỗi data)
             // Ta chỉ trừ tối đa số tiền đang có trong heldBalance
             // (Hoặc throw exception tùy logic chặt chẽ của bạn)
             log.warn("Cảnh báo: HeldBalance thực tế nhỏ hơn khoản Hold ID: " + holdId);
        }

        wallet.setHeldBalance(wallet.getHeldBalance() - amount);
        wallet.setAvailableBalance(wallet.getAvailableBalance() + amount);
        walletRepository.save(wallet);

        // 4. Cập nhật trạng thái Hold
        hold.setStatus("RELEASED");
        hold.setReleasedAt(LocalDateTime.now());
        walletHoldRepository.save(hold);

        // 5. Ghi Ledger (Lịch sử biến động)
        WalletLedgerEntryEntity ledger = new WalletLedgerEntryEntity();
        ledger.setWallet(wallet);
        ledger.setType("HOLD_RELEASE_MANUAL"); // Loại giao dịch đặc biệt
        ledger.setDirection("CREDIT"); // Cộng tiền vào khả dụng
        ledger.setAmount(amount);
        ledger.setRefType("WALLET_HOLD");
        ledger.setRefId(holdId);
        ledger.setIdempotencyKey("RELEASE_" + holdId + "_" + UUID.randomUUID().toString());
        ledger.setCreatedAt(LocalDateTime.now());
        ledgerRepository.save(ledger);

        // 6. Ghi Audit Log (Admin Action)
        UserEntity adminUser = userRepository.findById(adminId).orElse(null);
        AdminActionEntity action = new AdminActionEntity();
        action.setAdminUser(adminUser);
        action.setActionType("RELEASE_HOLD");
        action.setTargetType("WALLET_HOLD");
        action.setTargetId(holdId);
        action.setReason(reason);
        action.setCreatedAt(LocalDateTime.now());
        adminActionRepository.save(action);
    }

	// [TÍNH NĂNG 1] Xuất Excel
	public void exportSnapshotsToExcel(HttpServletResponse response, LocalDate date) throws IOException {
		// 1. Lấy dữ liệu (theo ngày hoặc tất cả)
		List<BalanceSnapshotEntity> snapshots;
		if (date != null) {
			// Cần đảm bảo Repo có hàm findByAsOfDate trả về List (không phải Page)
			// Hoặc bạn dùng hàm findAll rồi filter stream nếu lười sửa Repo
			snapshots = snapshotRepository.findAll().stream().filter(s -> s.getAsOfDate().equals(date))
					.collect(Collectors.toList());
		} else {
			snapshots = snapshotRepository.findAll(Sort.by("createdAt").descending());
		}

		// 2. Tạo file Excel
		Workbook workbook = new XSSFWorkbook();
		Sheet sheet = workbook.createSheet("Doi_soat_Vi");

		// Header
		Row headerRow = sheet.createRow(0);
		String[] columns = { "ID", "Username", "Email", "Ngày chốt", "Số dư Khả dụng", "Số dư Treo", "Tổng thực tế",
				"Thời gian tạo" };
		for (int i = 0; i < columns.length; i++) {
			Cell cell = headerRow.createCell(i);
			cell.setCellValue(columns[i]);
			CellStyle style = workbook.createCellStyle();
			Font font = workbook.createFont();
			font.setBold(true);
			style.setFont(font);
			cell.setCellStyle(style);
		}

		// Data
		int rowNum = 1;
		for (BalanceSnapshotEntity snap : snapshots) {
			Row row = sheet.createRow(rowNum++);
			row.createCell(0).setCellValue(snap.getId());
			row.createCell(1).setCellValue(snap.getWallet().getUser().getUsername());
			row.createCell(2).setCellValue(snap.getWallet().getUser().getEmail());
			row.createCell(3).setCellValue(snap.getAsOfDate().toString());
			row.createCell(4).setCellValue(snap.getAvailableBalance());
			row.createCell(5).setCellValue(snap.getHeldBalance());
			row.createCell(6).setCellValue(snap.getAvailableBalance() + snap.getHeldBalance());
			row.createCell(7).setCellValue(snap.getCreatedAt().toString());
		}

		// Auto size cột
		for (int i = 0; i < columns.length; i++) {
			sheet.autoSizeColumn(i);
		}

		// 3. Ghi ra Response
		response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
		String fileName = "Snapshot_" + (date != null ? date.toString() : "All") + ".xlsx";
		response.setHeader("Content-Disposition", "attachment; filename=" + fileName);

		workbook.write(response.getOutputStream());
		workbook.close();
	}

	

	// --- Helper Mappers (Viết thủ công vì không dùng MapStruct) ---

	private WalletLedgerDto mapToLedgerDto(WalletLedgerEntryEntity entity) {
		WalletLedgerDto dto = new WalletLedgerDto();
		dto.setId(entity.getId());
		dto.setType(entity.getType());
		dto.setDirection(entity.getDirection());
		dto.setAmount(entity.getAmount());
		dto.setRefType(entity.getRefType());
		dto.setRefId(entity.getRefId());
		dto.setCreatedAt(entity.getCreatedAt());
		return dto;
	}

	private WalletHoldDto mapToHoldDto(WalletHoldEntity entity) {
		WalletHoldDto dto = new WalletHoldDto();
		dto.setId(entity.getId());
		dto.setHoldType(entity.getHoldType());
		dto.setAmount(entity.getAmount());
		dto.setStatus(entity.getStatus());
		dto.setRefType(entity.getRefType());
		dto.setRefId(entity.getRefId());
		dto.setCreatedAt(entity.getCreatedAt());
		dto.setReleasedAt(entity.getReleasedAt());
		return dto;
	}

	// Helper mapper
	private WalletSummaryDto mapToDto(WalletEntity w) {
		WalletSummaryDto dto = new WalletSummaryDto();
		dto.setWalletId(w.getId());
		dto.setUserId(w.getUser().getId());
		dto.setUsername(w.getUser().getUsername());
		dto.setEmail(w.getUser().getEmail());
		dto.setAvailableBalance(w.getAvailableBalance());
		dto.setHeldBalance(w.getHeldBalance());
		dto.setLifetimeEarned(w.getLifetimeEarned());
		dto.setStatus(w.getUser().getStatus());
		dto.setLastUpdated(w.getUpdatedAt());
		return dto;
	}
}