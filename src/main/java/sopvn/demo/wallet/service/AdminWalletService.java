package sopvn.demo.wallet.service;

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
import sopvn.demo.admin.entity.AdminActionEntity;
import sopvn.demo.admin.repository.AdminActionRepository;
import sopvn.demo.core.entity.UserEntity;
import sopvn.demo.core.repository.UserRepository;
import sopvn.demo.wallet.dto.BalanceAdjustmentRequest;
import sopvn.demo.wallet.dto.WalletHoldDto;
import sopvn.demo.wallet.dto.WalletLedgerDto;
import sopvn.demo.wallet.dto.WalletSummaryDto;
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
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

@Service
public class AdminWalletService {
    private static final Logger log = LoggerFactory.getLogger(AdminWalletService.class);

    private static final int EXPORT_PAGE_SIZE = 1000;
    private static final int EXPORT_MAX_ROWS   = 100_000;

    @Autowired private WalletRepository walletRepository;
    @Autowired private WalletLedgerEntryRepository ledgerRepository;
    @Autowired private AdminActionRepository adminActionRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private WalletHoldRepository walletHoldRepository;
    @Autowired private WalletBalanceSnapshotRepository snapshotRepository;

    public AdminWalletService() {}

    // ─────────────────────────────────────────────
    // 1. Danh sách ví
    // ─────────────────────────────────────────────
    public Page<WalletSummaryDto> getWallets(String keyword, String status, Long minBalance,
                                              Long maxBalance, Boolean hasHeldBalance, Pageable pageable) {
        return walletRepository.searchWallets(keyword, status, minBalance, maxBalance,
                hasHeldBalance, pageable).map(this::mapToDto);
    }

    // ─────────────────────────────────────────────
    // 2. Chi tiết ví
    // ─────────────────────────────────────────────
    public WalletSummaryDto getWalletDetail(Long walletId) {
        // FIX: dùng findByIdWithUser (JOIN FETCH) thay vì findById (lazy)
        // vì method này không @Transactional — session đóng trước khi mapToDto đọc user
        WalletEntity wallet = walletRepository.findByIdWithUser(walletId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy ví #" + walletId));
        return mapToDto(wallet);
    }

    /**
     * FIX: Lookup ví theo userId (dùng cho link từ trang Deposit).
     * Deposit chỉ biết user.id, không biết wallet.id vì 2 bảng có sequence riêng.
     */
    public WalletSummaryDto getWalletByUserId(Long userId) {
        // FIX: dùng findByUserIdWithUser (JOIN FETCH) thay vì findByUserId (lazy)
        // vì method này không @Transactional — session đóng trước khi mapToDto đọc user
        WalletEntity wallet = walletRepository.findByUserIdWithUser(userId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy ví của user #" + userId));
        return mapToDto(wallet);
    }

    // ─────────────────────────────────────────────
    // 3. Điều chỉnh số dư (Admin)
    // ─────────────────────────────────────────────
    @Transactional(rollbackFor = Exception.class)
    @Retryable(retryFor = {ObjectOptimisticLockingFailureException.class},
               maxAttempts = 3, backoff = @Backoff(delay = 100))
    public void adjustBalance(Long walletId, BalanceAdjustmentRequest request, Long adminId) {
        String idempotencyKey = request.getTransactionId();
        if (!StringUtils.hasText(idempotencyKey)) {
            idempotencyKey = "ADMIN_ADJ_" + UUID.randomUUID().toString();
        }

        WalletEntity wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy ví #" + walletId));
        UserEntity adminUser = userRepository.findById(adminId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy Admin #" + adminId));

        long amount    = request.getAmount();
        String direction = request.getType().toUpperCase();

        if ("CREDIT".equals(direction)) {
            wallet.setAvailableBalance(wallet.getAvailableBalance() + amount);
            wallet.setLifetimeEarned(wallet.getLifetimeEarned() + amount);
        } else if ("DEBIT".equals(direction)) {
            if (wallet.getAvailableBalance() < amount) {
                throw new RuntimeException("Số dư không đủ để trừ. Hiện có: "
                        + wallet.getAvailableBalance() + " CHIP, cần trừ: " + amount + " CHIP.");
            }
            wallet.setAvailableBalance(wallet.getAvailableBalance() - amount);
        } else {
            throw new RuntimeException("Loại điều chỉnh không hợp lệ: " + direction);
        }

        walletRepository.save(wallet);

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

        AdminActionEntity actionLog = new AdminActionEntity();
        actionLog.setAdminUser(adminUser);
        actionLog.setActionType("ADJUST_BALANCE");
        actionLog.setTargetType("WALLET");
        actionLog.setTargetId(walletId);
        actionLog.setReason(request.getReason() + " | TxId: " + idempotencyKey);
        actionLog.setCreatedAt(LocalDateTime.now());
        adminActionRepository.save(actionLog);
    }

    // ─────────────────────────────────────────────
    // 4. Ledger
    // ─────────────────────────────────────────────
    public Page<WalletLedgerDto> getWalletLedger(Long walletId, Pageable pageable) {
        if (!walletRepository.existsById(walletId)) {
            throw new RuntimeException("Không tìm thấy ví #" + walletId);
        }
        return ledgerRepository.findByWalletIdOrderByCreatedAtDesc(walletId, pageable)
                .map(this::mapToLedgerDto);
    }

    // ─────────────────────────────────────────────
    // 5. Holds
    // ─────────────────────────────────────────────
    public List<WalletHoldDto> getWalletHolds(Long walletId) {
        if (!walletRepository.existsById(walletId)) {
            throw new RuntimeException("Không tìm thấy ví #" + walletId);
        }
        return walletHoldRepository.findByWalletIdOrderByCreatedAtDesc(walletId)
                .stream().map(this::mapToHoldDto).collect(Collectors.toList());
    }

    public Page<WalletHoldEntity> getAllHolds(String keyword, String status, Pageable pageable) {
        return walletHoldRepository.searchHolds(keyword, status, pageable);
    }

    public Long getTotalHeldAmount() {
        Long total = walletHoldRepository.sumTotalActiveHolds();
        return total != null ? total : 0L;
    }

    // ─────────────────────────────────────────────
    // 6. Wallet Stats
    // ─────────────────────────────────────────────
    public Map<String, Long> getWalletStats() {
        Map<String, Long> stats = new HashMap<>();
        Long totalAvailable = walletRepository.sumTotalAvailable();
        Long totalHeld      = walletRepository.sumTotalHeld();
        stats.put("totalAvailable", totalAvailable != null ? totalAvailable : 0L);
        stats.put("totalHeld",      totalHeld      != null ? totalHeld      : 0L);
        stats.put("totalWallets",   walletRepository.count());
        return stats;
    }

    // ─────────────────────────────────────────────
    // 7. Release Hold thủ công
    // ─────────────────────────────────────────────
    @Transactional
    public void releaseHoldManually(Long holdId, Long adminId, String reason) {
        WalletHoldEntity hold = walletHoldRepository.findById(holdId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy khoản Hold #" + holdId));

        if ("RELEASED".equals(hold.getStatus()) || "CONSUMED".equals(hold.getStatus())) {
            throw new RuntimeException("Khoản hold này đã được xử lý rồi (status: " + hold.getStatus() + ")!");
        }

        WalletEntity wallet = hold.getWallet();
        long amount = hold.getAmount();

        if (wallet.getHeldBalance() < amount) {
            log.warn("Cảnh báo: HeldBalance ({}) nhỏ hơn khoản Hold #{} ({}). Sẽ reset về 0.",
                    wallet.getHeldBalance(), holdId, amount);
        }

        wallet.setHeldBalance(Math.max(0L, wallet.getHeldBalance() - amount));
        wallet.setAvailableBalance(wallet.getAvailableBalance() + amount);
        walletRepository.save(wallet);

        hold.setStatus("RELEASED");
        hold.setReleasedAt(LocalDateTime.now());
        walletHoldRepository.save(hold);

        WalletLedgerEntryEntity ledger = new WalletLedgerEntryEntity();
        ledger.setWallet(wallet);
        ledger.setType("HOLD_RELEASE_MANUAL");
        ledger.setDirection("CREDIT");
        ledger.setAmount(amount);
        ledger.setRefType("WALLET_HOLD");
        ledger.setRefId(holdId);
        ledger.setIdempotencyKey("RELEASE_" + holdId + "_" + UUID.randomUUID());
        ledger.setCreatedAt(LocalDateTime.now());
        ledgerRepository.save(ledger);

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

    // ─────────────────────────────────────────────
    // 8. Reconciliation (Balance Snapshots)
    // ─────────────────────────────────────────────
    @Scheduled(cron = "0 0 0 * * ?")
    @Transactional
    public void createDailySnapshots() {
        log.info("Job: Bắt đầu chốt sổ tự động cho ngày hôm qua...");
        processSnapshotsForDate(LocalDate.now().minusDays(1));
        log.info("Job: Hoàn tất chốt sổ.");
    }

    @Transactional
    public void triggerManualSnapshot() {
        log.info("Manual: Admin kích hoạt chốt sổ thủ công cho hôm nay...");
        processSnapshotsForDate(LocalDate.now());
    }

    private void processSnapshotsForDate(LocalDate asOfDate) {
        int page = 0;
        Page<WalletEntity> walletPage;

        do {
            walletPage = walletRepository.findAll(
                    PageRequest.of(page, EXPORT_PAGE_SIZE, Sort.by("id").ascending()));

            for (WalletEntity wallet : walletPage.getContent()) {
                BalanceSnapshotEntity snapshot = snapshotRepository
                        .findByWalletIdAndAsOfDate(wallet.getId(), asOfDate)
                        .orElse(new BalanceSnapshotEntity());

                snapshot.setWallet(wallet);
                snapshot.setAsOfDate(asOfDate);
                snapshot.setAvailableBalance(wallet.getAvailableBalance());
                snapshot.setHeldBalance(wallet.getHeldBalance());
                // @CreatedDate tự xử lý khi INSERT; khi UPDATE giữ nguyên giá trị gốc.

                snapshotRepository.save(snapshot);
            }
            page++;
        } while (walletPage.hasNext());
    }

    public Page<BalanceSnapshotEntity> getAllSnapshots(LocalDate date, Pageable pageable) {
        if (date != null) {
            return snapshotRepository.findByAsOfDate(date, pageable);
        }
        return snapshotRepository.findAllWithUser(pageable);
    }

    // ─────────────────────────────────────────────
    // 9. Export Excel (streaming — tránh OOM)
    // ─────────────────────────────────────────────
    public void exportSnapshotsToExcel(HttpServletResponse response, LocalDate date) throws IOException {
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        String fileName = "Snapshot_" + (date != null ? date.toString() : "All") + ".xlsx";
        response.setHeader("Content-Disposition", "attachment; filename=" + fileName);

        SXSSFWorkbook workbook = new SXSSFWorkbook(500);
        workbook.setCompressTempFiles(true);
        try {
            Sheet sheet = workbook.createSheet("Doi_soat_Vi");

            CellStyle headerStyle = workbook.createCellStyle();
            Font font = workbook.createFont();
            font.setBold(true);
            headerStyle.setFont(font);
            headerStyle.setFillForegroundColor(IndexedColors.LIGHT_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            Row headerRow = sheet.createRow(0);
            String[] columns = {"ID", "Username", "Email", "Ngày chốt",
                    "Số dư Khả dụng (CHIP)", "Số dư Treo (CHIP)", "Tổng (CHIP)", "Thời gian tạo snapshot"};
            for (int i = 0; i < columns.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(columns[i]);
                cell.setCellStyle(headerStyle);
            }

            int rowNum = 1;
            int page   = 0;
            Page<BalanceSnapshotEntity> chunk;
            Sort sort  = Sort.by("id").ascending();

            do {
                if (date != null) {
                    chunk = snapshotRepository.findByAsOfDate(date, PageRequest.of(page, EXPORT_PAGE_SIZE, sort));
                } else {
                    chunk = snapshotRepository.findAllWithUser(PageRequest.of(page, EXPORT_PAGE_SIZE, Sort.by("createdAt").descending()));
                }

                for (BalanceSnapshotEntity snap : chunk.getContent()) {
                    if (rowNum > EXPORT_MAX_ROWS) {
                        sheet.createRow(rowNum).createCell(0)
                                .setCellValue("⚠ Giới hạn " + EXPORT_MAX_ROWS + " dòng. Vui lòng lọc theo ngày cụ thể.");
                        break;
                    }
                    Row row = sheet.createRow(rowNum++);
                    row.createCell(0).setCellValue(snap.getId());
                    row.createCell(1).setCellValue(snap.getWallet().getUser().getUsername());
                    row.createCell(2).setCellValue(snap.getWallet().getUser().getEmail());
                    row.createCell(3).setCellValue(snap.getAsOfDate().toString());
                    row.createCell(4).setCellValue(snap.getAvailableBalance());
                    row.createCell(5).setCellValue(snap.getHeldBalance());
                    row.createCell(6).setCellValue(snap.getAvailableBalance() + snap.getHeldBalance());
                    row.createCell(7).setCellValue(snap.getCreatedAt() != null ? snap.getCreatedAt().toString() : "");
                }

                if (rowNum > EXPORT_MAX_ROWS) break;
                page++;
            } while (chunk.hasNext());

            workbook.write(response.getOutputStream());
        } finally {
            workbook.dispose();
            workbook.close();
        }
    }

    public void exportLedgerToExcel(HttpServletResponse response, Long walletId) throws IOException {
        if (!walletRepository.existsById(walletId)) {
            throw new RuntimeException("Không tìm thấy ví #" + walletId);
        }

        WalletSummaryDto walletInfo = getWalletDetail(walletId);

        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        String fileName = "Ledger_" + walletInfo.getUsername() + "_" + LocalDate.now() + ".xlsx";
        response.setHeader("Content-Disposition", "attachment; filename=" + fileName);

        SXSSFWorkbook workbook = new SXSSFWorkbook(500);
        workbook.setCompressTempFiles(true);
        try {
            Sheet sheet = workbook.createSheet("Lich_su_Giao_dich");

            CellStyle headerStyle = workbook.createCellStyle();
            Font boldFont = workbook.createFont();
            boldFont.setBold(true);
            headerStyle.setFont(boldFont);
            headerStyle.setFillForegroundColor(IndexedColors.LIGHT_GREEN.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            Row headerRow = sheet.createRow(0);
            String[] columns = {"Thời gian", "Loại GD", "Chiều", "Số CHIP",
                    "Ref Type", "Ref ID", "Idempotency Key"};
            for (int i = 0; i < columns.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(columns[i]);
                cell.setCellStyle(headerStyle);
            }

            int rowNum = 1;
            int page   = 0;
            Page<WalletLedgerEntryEntity> chunk;

            do {
                chunk = ledgerRepository.findByWalletIdOrderByCreatedAtDesc(walletId, PageRequest.of(page, EXPORT_PAGE_SIZE));

                for (WalletLedgerEntryEntity item : chunk.getContent()) {
                    if (rowNum > EXPORT_MAX_ROWS) {
                        sheet.createRow(rowNum).createCell(0)
                                .setCellValue("⚠ Giới hạn " + EXPORT_MAX_ROWS + " dòng.");
                        break;
                    }
                    Row row = sheet.createRow(rowNum++);
                    row.createCell(0).setCellValue(item.getCreatedAt() != null ? item.getCreatedAt().toString() : "");
                    row.createCell(1).setCellValue(item.getType());
                    row.createCell(2).setCellValue(item.getDirection());
                    row.createCell(3).setCellValue(item.getAmount() != null ? item.getAmount() : 0L);
                    row.createCell(4).setCellValue(item.getRefType() != null ? item.getRefType() : "");
                    row.createCell(5).setCellValue(item.getRefId() != null ? item.getRefId().toString() : "");
                    row.createCell(6).setCellValue(item.getIdempotencyKey() != null ? item.getIdempotencyKey() : "");
                }

                if (rowNum > EXPORT_MAX_ROWS) break;
                page++;
            } while (chunk.hasNext());

            workbook.write(response.getOutputStream());
        } finally {
            workbook.dispose();
            workbook.close();
        }
    }

    // ─────────────────────────────────────────────
    // Private Mappers
    // ─────────────────────────────────────────────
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

    private WalletLedgerDto mapToLedgerDto(WalletLedgerEntryEntity e) {
        WalletLedgerDto dto = new WalletLedgerDto();
        dto.setId(e.getId());
        dto.setType(e.getType());
        dto.setDirection(e.getDirection());
        dto.setAmount(e.getAmount());
        dto.setRefType(e.getRefType());
        dto.setRefId(e.getRefId());
        dto.setCreatedAt(e.getCreatedAt());
        return dto;
    }

    private WalletHoldDto mapToHoldDto(WalletHoldEntity e) {
        WalletHoldDto dto = new WalletHoldDto();
        dto.setId(e.getId());
        dto.setHoldType(e.getHoldType());
        dto.setAmount(e.getAmount());
        dto.setStatus(e.getStatus());
        dto.setRefType(e.getRefType());
        dto.setRefId(e.getRefId());
        dto.setCreatedAt(e.getCreatedAt());
        dto.setReleasedAt(e.getReleasedAt());
        return dto;
    }
}