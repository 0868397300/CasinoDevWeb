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
import org.springframework.transaction.annotation.Isolation;
import org.springframework.util.StringUtils;
import sopvn.demo.admin.entity.AdminActionEntity;
import sopvn.demo.admin.repository.AdminActionRepository;
import sopvn.demo.core.entity.UserEntity;
import sopvn.demo.core.repository.UserRepository;
import sopvn.demo.wallet.dto.BalanceAdjustmentRequest;
import sopvn.demo.wallet.dto.WalletHoldDto;
import sopvn.demo.wallet.dto.WalletLedgerDto;
import sopvn.demo.wallet.dto.WalletSummaryDto;
import sopvn.demo.wallet.dto.BalanceSnapshotDto;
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
    @Autowired private WalletAuditDetailService auditDetailService;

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
        WalletEntity wallet = walletRepository.findByIdWithUser(walletId)
                .orElseThrow(() -> new RuntimeException("Wallet not found #" + walletId));
        return mapToDto(wallet);
    }

    /**
     * Lookup ví theo userId (dùng cho link từ trang Deposit).
     */
    public WalletSummaryDto getWalletByUserId(Long userId) {
        WalletEntity wallet = walletRepository.findByUserIdWithUser(userId)
                .orElseThrow(() -> new RuntimeException("Wallet not found for user #" + userId));
        return mapToDto(wallet);
    }

    // ─────────────────────────────────────────────
    // 3. Điều chỉnh số dư (Admin)
    // ─────────────────────────────────────────────
    @Transactional(isolation = Isolation.REPEATABLE_READ, rollbackFor = Exception.class)
    @Retryable(retryFor = {ObjectOptimisticLockingFailureException.class},
               maxAttempts = 3, backoff = @Backoff(delay = 150))
    public void adjustBalance(Long walletId, BalanceAdjustmentRequest request, Long adminId) {
        String idempotencyKey = request.getTransactionId();
        if (!StringUtils.hasText(idempotencyKey)) {
            idempotencyKey = "ADMIN_ADJ_" + UUID.randomUUID().toString();
        }

        // Anti-duplication transaction check (Idempotency Check)
        if (ledgerRepository.existsByIdempotencyKey(idempotencyKey)) {
            throw new RuntimeException("Transaction rejected due to duplication (Idempotency check failed: " + idempotencyKey + ").");
        }

        WalletEntity wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> new RuntimeException("Wallet not found #" + walletId));
        UserEntity adminUser = userRepository.findById(adminId)
                .orElseThrow(() -> new RuntimeException("Admin not found #" + adminId));

        long amount    = request.getAmount();
        String direction = request.getType().toUpperCase();

        if (amount <= 0) {
            throw new IllegalArgumentException("Adjustment chip amount must be greater than 0!");
        }

        // ── Kiểm toán dòng tiền kép (Double-Entry Ledger Validation) ──
        Long currentTotal = wallet.getAvailableBalance() + wallet.getHeldBalance();
        Long ledgerSum = ledgerRepository.sumAmountByWalletId(walletId);
        if (ledgerSum == null) ledgerSum = 0L;

        String auditWarning = "";
        if (!currentTotal.equals(ledgerSum)) {
            long discrepancy = currentTotal - ledgerSum;
            log.warn("Ledger audit detected balance mismatch for wallet #{}: Wallet balance = {}, Ledger total = {}, Discrepancy = {}",
                    walletId, currentTotal, ledgerSum, discrepancy);
            auditWarning = String.format("[DISCREPANCY WARNING! Wallet balance %d CHIP deviates from Ledger %d CHIP (Discrepancy: %d CHIP)] ",
                    currentTotal, ledgerSum, discrepancy);
        }

        if ("CREDIT".equals(direction)) {
            wallet.setAvailableBalance(wallet.getAvailableBalance() + amount);
            wallet.setLifetimeEarned(wallet.getLifetimeEarned() + amount);
        } else if ("DEBIT".equals(direction)) {
            if (wallet.getAvailableBalance() < amount) {
                throw new RuntimeException("Insufficient balance to deduct. Available: "
                        + wallet.getAvailableBalance() + " CHIP, required: " + amount + " CHIP.");
            }
            wallet.setAvailableBalance(wallet.getAvailableBalance() - amount);
        } else {
            throw new RuntimeException("Invalid adjustment type: " + direction);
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
            throw new RuntimeException("Transaction rejected due to duplication (Data integrity error).");
        }

        AdminActionEntity actionLog = new AdminActionEntity();
        actionLog.setAdminUser(adminUser);
        actionLog.setActionType("ADJUST_BALANCE");
        actionLog.setTargetType("WALLET");
        actionLog.setTargetId(walletId);
        actionLog.setReason(auditWarning + request.getReason() + " | TxId: " + idempotencyKey);
        actionLog.setCreatedAt(LocalDateTime.now());
        adminActionRepository.save(actionLog);
    }

    // ─────────────────────────────────────────────
    // 4. Ledger
    // ─────────────────────────────────────────────
    @Transactional(readOnly = true)
    public Page<WalletLedgerDto> getWalletLedger(Long walletId, Pageable pageable) {
        if (!walletRepository.existsById(walletId)) {
            throw new RuntimeException("Wallet not found #" + walletId);
        }
        return ledgerRepository.findByWalletId(walletId, pageable)
                .map(this::mapToLedgerDto);
    }

    // ─────────────────────────────────────────────
    // 5. Holds
    // ─────────────────────────────────────────────
    @Transactional(readOnly = true)
    public List<WalletHoldDto> getWalletHolds(Long walletId) {
        if (!walletRepository.existsById(walletId)) {
            throw new RuntimeException("Wallet not found #" + walletId);
        }
        return walletHoldRepository.findByWalletIdOrderByCreatedAtDesc(walletId)
                .stream().map(this::mapToHoldDto).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public Page<WalletHoldDto> getAllHolds(String keyword, String status, String holdType, String refType, Pageable pageable) {
        return walletHoldRepository.searchHolds(keyword, status, holdType, refType, pageable)
                .map(this::mapToHoldDto);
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
    @Transactional(isolation = Isolation.REPEATABLE_READ, rollbackFor = Exception.class)
    @Retryable(retryFor = {ObjectOptimisticLockingFailureException.class},
               maxAttempts = 3, backoff = @Backoff(delay = 150))
    public void releaseHoldManually(Long holdId, Long adminId, String reason) {
        // Strict Idempotency Check for hold release
        String idempotencyKey = "RELEASE_HOLD_" + holdId;
        if (ledgerRepository.existsByIdempotencyKey(idempotencyKey)) {
            throw new RuntimeException("This release request has already been processed (Idempotency key: " + idempotencyKey + ").");
        }

        WalletHoldEntity hold = walletHoldRepository.findById(holdId)
                .orElseThrow(() -> new RuntimeException("Hold amount not found #" + holdId));

        if ("RELEASED".equals(hold.getStatus()) || "CONSUMED".equals(hold.getStatus())) {
            throw new RuntimeException("This hold has already been processed (status: " + hold.getStatus() + ")!");
        }

        WalletEntity wallet = hold.getWallet();
        long amount = hold.getAmount();

        if (wallet.getHeldBalance() < amount) {
            log.warn("Warning: HeldBalance ({}) is less than Hold #{} ({}). Will reset to 0.",
                    wallet.getHeldBalance(), holdId, amount);
        }

        // Double-entry ledger audit prior to operation
        Long currentTotal = wallet.getAvailableBalance() + wallet.getHeldBalance();
        Long ledgerSum = ledgerRepository.sumAmountByWalletId(wallet.getId());
        if (ledgerSum == null) ledgerSum = 0L;

        String auditWarning = "";
        if (!currentTotal.equals(ledgerSum)) {
            long discrepancy = currentTotal - ledgerSum;
            log.warn("Audit detected discrepancy before releasing hold for wallet #{}: Balance = {}, Ledger = {}, Deviation = {}",
                    wallet.getId(), currentTotal, ledgerSum, discrepancy);
            auditWarning = String.format("[DISCREPANCY WARNING! Wallet balance deviates from Ledger by %d CHIP] ", discrepancy);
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
        ledger.setIdempotencyKey(idempotencyKey);
        ledger.setCreatedAt(LocalDateTime.now());
        ledgerRepository.save(ledger);

        UserEntity adminUser = userRepository.findById(adminId).orElse(null);
        AdminActionEntity action = new AdminActionEntity();
        action.setAdminUser(adminUser);
        action.setActionType("RELEASE_HOLD");
        action.setTargetType("WALLET_HOLD");
        action.setTargetId(holdId);
        action.setReason(auditWarning + reason);
        action.setCreatedAt(LocalDateTime.now());
        adminActionRepository.save(action);
    }

    // ─────────────────────────────────────────────
    // 7.5. Đóng băng (Hold) số dư thủ công
    // ─────────────────────────────────────────────
    @Transactional(isolation = Isolation.REPEATABLE_READ, rollbackFor = Exception.class)
    @Retryable(retryFor = {ObjectOptimisticLockingFailureException.class},
               maxAttempts = 3, backoff = @Backoff(delay = 150))
    public void holdBalanceManually(Long userId, long amount, String reason, Long adminId) {
        WalletEntity wallet = walletRepository.findByUserId(userId)
                .orElseThrow(() -> new RuntimeException("Wallet not found for user #" + userId));

        if (amount <= 0) {
            throw new IllegalArgumentException("Frozen amount must be greater than 0 CHIP!");
        }

        if (wallet.getAvailableBalance() < amount) {
            throw new RuntimeException("Insufficient available balance to freeze! Available: " 
                    + wallet.getAvailableBalance() + " CHIP, required to freeze: " + amount + " CHIP.");
        }

        // ── Kiểm toán dòng tiền kép trước khi thao tác ──
        Long currentTotal = wallet.getAvailableBalance() + wallet.getHeldBalance();
        Long ledgerSum = ledgerRepository.sumAmountByWalletId(wallet.getId());
        if (ledgerSum == null) ledgerSum = 0L;

        String auditWarning = "";
        if (!currentTotal.equals(ledgerSum)) {
            long discrepancy = currentTotal - ledgerSum;
            log.warn("Audit detected discrepancy before freezing wallet #{}: Balance = {}, Ledger = {}, Deviation = {}",
                    wallet.getId(), currentTotal, ledgerSum, discrepancy);
            auditWarning = String.format("[DISCREPANCY WARNING! Wallet balance deviates from Ledger by %d CHIP] ", discrepancy);
        }

        // 1. Cập nhật số dư ví
        wallet.setAvailableBalance(wallet.getAvailableBalance() - amount);
        wallet.setHeldBalance(wallet.getHeldBalance() + amount);
        walletRepository.save(wallet);

        // 2. Tạo Admin Action Log
        UserEntity adminUser = userRepository.findById(adminId).orElse(null);
        AdminActionEntity action = new AdminActionEntity();
        action.setAdminUser(adminUser);
        action.setActionType("MANUAL_HOLD");
        action.setTargetType("WALLET");
        action.setTargetId(wallet.getId());
        action.setReason(auditWarning + reason);
        action.setCreatedAt(LocalDateTime.now());
        adminActionRepository.save(action);

        // 3. Tạo Wallet Hold
        WalletHoldEntity hold = new WalletHoldEntity();
        hold.setWallet(wallet);
        hold.setHoldType("MANUAL_HOLD");
        hold.setAmount(amount);
        hold.setStatus("HELD");
        hold.setRefType("ADMIN_ACTION");
        hold.setRefId(action.getId());
        hold.setCreatedAt(LocalDateTime.now());
        walletHoldRepository.save(hold);

        // 4. Tạo Ledger Entry (Idempotent by hold ID)
        String idempotencyKey = "HOLD_MANUAL_" + hold.getId();
        WalletLedgerEntryEntity ledger = new WalletLedgerEntryEntity();
        ledger.setWallet(wallet);
        ledger.setType("HOLD_MANUAL");
        ledger.setDirection("DEBIT");
        ledger.setAmount(amount);
        ledger.setRefType("WALLET_HOLD");
        ledger.setRefId(hold.getId());
        ledger.setIdempotencyKey(idempotencyKey);
        ledger.setCreatedAt(LocalDateTime.now());
        ledgerRepository.save(ledger);
    }

    // ─────────────────────────────────────────────
    // 8. Reconciliation (Balance Snapshots)
    // ─────────────────────────────────────────────
    @Scheduled(cron = "0 0 0 * * ?")
    @Transactional(isolation = Isolation.REPEATABLE_READ, rollbackFor = Exception.class)
    public void createDailySnapshots() {
        log.info("Job: Starting automatic closing of yesterday's ledger...");
        processSnapshotsForDate(LocalDate.now().minusDays(1));
        log.info("Job: Completed ledger closing.");
    }

    @Transactional(isolation = Isolation.REPEATABLE_READ, rollbackFor = Exception.class)
    public void triggerManualSnapshot() {
        log.info("Manual: Admin triggered manual ledger closing for today...");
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
                snapshot.setCreatedAt(LocalDateTime.now());

                snapshotRepository.save(snapshot);
            }
            page++;
        } while (walletPage.hasNext());
    }

    @Transactional(readOnly = true)
    public Page<BalanceSnapshotDto> getAllSnapshots(LocalDate date, Pageable pageable) {
        Page<BalanceSnapshotEntity> page;
        if (date != null) {
            page = snapshotRepository.findByAsOfDate(date, pageable);
        } else {
            page = snapshotRepository.findAllWithUser(pageable);
        }
        return page.map(this::mapSnapshotForReconciliation);
    }

    private BalanceSnapshotDto mapSnapshotForReconciliation(BalanceSnapshotEntity snap) {
        Long walletId = snap.getWallet().getId();
        LocalDateTime cutoff = reconciliationCutoff(snap);

        // Ledger CREDIT/DEBIT đang phản ánh số dư khả dụng, không phải available + held.
        Long ledgerAvailable = ledgerRepository.sumAmountByWalletIdBefore(walletId, cutoff);
        if (ledgerAvailable == null) ledgerAvailable = 0L;

        // Đối soát held_balance bằng các hold còn hiệu lực đúng tại thời điểm snapshot.
        Long activeHoldSum = walletHoldRepository.sumActiveHoldAmountAt(walletId, cutoff);
        if (activeHoldSum == null) activeHoldSum = 0L;

        long available = snap.getAvailableBalance() == null ? 0L : snap.getAvailableBalance();
        long held = snap.getHeldBalance() == null ? 0L : snap.getHeldBalance();
        long availableDiff = available - ledgerAvailable;
        long heldDiff = held - activeHoldSum;
        boolean hasDiscrepancy = availableDiff != 0L || heldDiff != 0L;

        return new BalanceSnapshotDto(
                snap.getId(),
                walletId,
                snap.getWallet().getUser().getUsername(),
                snap.getWallet().getUser().getEmail(),
                snap.getAsOfDate(),
                available,
                held,
                snap.getCreatedAt(),
                ledgerAvailable,
                availableDiff,
                activeHoldSum,
                heldDiff,
                hasDiscrepancy
        );
    }

    private LocalDateTime reconciliationCutoff(BalanceSnapshotEntity snap) {
        LocalDateTime capturedAt = snap.getCreatedAt();
        LocalDate asOfDate = snap.getAsOfDate();
        if (asOfDate != null && capturedAt != null && asOfDate.isBefore(capturedAt.toLocalDate())) {
            // Snapshot cuối ngày quá khứ: chỉ lấy giao dịch trước 00:00 ngày kế tiếp.
            return asOfDate.plusDays(1).atStartOfDay();
        }
        if (capturedAt != null) {
            return capturedAt.plusNanos(1);
        }
        return (asOfDate != null ? asOfDate.plusDays(1) : LocalDate.now().plusDays(1)).atStartOfDay();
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
            Sheet sheet = workbook.createSheet("Wallet_Reconciliation");

            CellStyle headerStyle = workbook.createCellStyle();
            Font font = workbook.createFont();
            font.setBold(true);
            headerStyle.setFont(font);
            headerStyle.setFillForegroundColor(IndexedColors.LIGHT_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            Row headerRow = sheet.createRow(0);
            String[] columns = {"ID", "Username", "Email", "Closing Date", "Snapshot Created At",
                    "Snapshot Available", "Ledger Available", "Available Difference",
                    "Snapshot Held", "Active Holds", "Held Difference", "Audit Status"};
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
                                .setCellValue("⚠ Limit of " + EXPORT_MAX_ROWS + " rows exceeded. Please filter by a specific date.");
                        break;
                    }
                    BalanceSnapshotDto audit = mapSnapshotForReconciliation(snap);

                    Row row = sheet.createRow(rowNum++);
                    row.createCell(0).setCellValue(audit.getId());
                    row.createCell(1).setCellValue(audit.getUsername());
                    row.createCell(2).setCellValue(audit.getEmail());
                    row.createCell(3).setCellValue(audit.getAsOfDate() != null ? audit.getAsOfDate().toString() : "");
                    row.createCell(4).setCellValue(audit.getCreatedAt() != null ? audit.getCreatedAt().toString() : "");
                    row.createCell(5).setCellValue(audit.getAvailableBalance());
                    row.createCell(6).setCellValue(audit.getLedgerSum());
                    row.createCell(7).setCellValue(audit.getAvailableDifference());
                    row.createCell(8).setCellValue(audit.getHeldBalance());
                    row.createCell(9).setCellValue(audit.getActiveHoldSum());
                    row.createCell(10).setCellValue(audit.getHeldDifference());
                    row.createCell(11).setCellValue(Boolean.TRUE.equals(audit.getHasDiscrepancy()) ? "MISMATCH" : "OK");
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
            throw new RuntimeException("Wallet not found #" + walletId);
        }

        WalletSummaryDto walletInfo = getWalletDetail(walletId);

        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        String fileName = "Ledger_" + walletInfo.getUsername() + "_" + LocalDate.now() + ".xlsx";
        response.setHeader("Content-Disposition", "attachment; filename=" + fileName);

        SXSSFWorkbook workbook = new SXSSFWorkbook(500);
        workbook.setCompressTempFiles(true);
        try {
            Sheet sheet = workbook.createSheet("Transaction_History");

            CellStyle headerStyle = workbook.createCellStyle();
            Font boldFont = workbook.createFont();
            boldFont.setBold(true);
            headerStyle.setFont(boldFont);
            headerStyle.setFillForegroundColor(IndexedColors.LIGHT_GREEN.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            Row headerRow = sheet.createRow(0);
            String[] columns = {"Time", "Transaction Type", "Direction", "Amount (CHIP)",
                    "Detailed Description", "Reference", "Reference Detail", "Idempotency Key"};
            for (int i = 0; i < columns.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(columns[i]);
                cell.setCellStyle(headerStyle);
            }

            int rowNum = 1;
            int page   = 0;
            Page<WalletLedgerEntryEntity> chunk;

            do {
                chunk = ledgerRepository.findByWalletId(walletId, PageRequest.of(page, EXPORT_PAGE_SIZE, Sort.by("createdAt").descending()));

                for (WalletLedgerEntryEntity item : chunk.getContent()) {
                    if (rowNum > EXPORT_MAX_ROWS) {
                        sheet.createRow(rowNum).createCell(0)
                                .setCellValue("⚠ Limit of " + EXPORT_MAX_ROWS + " rows exceeded.");
                        break;
                    }
                    WalletLedgerDto detail = mapToLedgerDto(item);
                    Row row = sheet.createRow(rowNum++);
                    row.createCell(0).setCellValue(item.getCreatedAt() != null ? item.getCreatedAt().toString() : "");
                    row.createCell(1).setCellValue(detail.getTypeLabel());
                    row.createCell(2).setCellValue(detail.getDirectionLabel());
                    row.createCell(3).setCellValue(item.getAmount() != null ? item.getAmount() : 0L);
                    row.createCell(4).setCellValue(detail.getDescription());
                    row.createCell(5).setCellValue(detail.getReferenceLabel());
                    row.createCell(6).setCellValue(detail.getReferenceDetail());
                    row.createCell(7).setCellValue(item.getIdempotencyKey() != null ? item.getIdempotencyKey() : "");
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

    public void exportGeneralLedgerToExcel(HttpServletResponse response, String keyword, String type, String direction, LocalDateTime startDate, LocalDateTime endDate) throws IOException {
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        String fileName = "General_Ledger_" + LocalDate.now() + ".xlsx";
        response.setHeader("Content-Disposition", "attachment; filename=" + fileName);

        SXSSFWorkbook workbook = new SXSSFWorkbook(500);
        workbook.setCompressTempFiles(true);
        try {
            Sheet sheet = workbook.createSheet("General_Ledger");

            CellStyle headerStyle = workbook.createCellStyle();
            Font boldFont = workbook.createFont();
            boldFont.setBold(true);
            headerStyle.setFont(boldFont);
            headerStyle.setFillForegroundColor(IndexedColors.LIGHT_GREEN.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            Row headerRow = sheet.createRow(0);
            String[] columns = {"Time", "Player", "Email", "Transaction Type", "Direction", "Amount (CHIP)",
                    "Detailed Description", "Reference", "Reference Detail", "Idempotency Key"};
            for (int i = 0; i < columns.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(columns[i]);
                cell.setCellStyle(headerStyle);
            }

            int rowNum = 1;
            int page   = 0;
            Page<WalletLedgerEntryEntity> chunk;

            do {
                chunk = ledgerRepository.searchLedger(
                        keyword != null && !keyword.isBlank() ? keyword.trim() : null,
                        type != null && !type.isBlank() ? type.trim() : null,
                        direction != null && !direction.isBlank() ? direction.trim() : null,
                        startDate,
                        endDate,
                        PageRequest.of(page, EXPORT_PAGE_SIZE, Sort.by("createdAt").descending())
                );

                for (WalletLedgerEntryEntity item : chunk.getContent()) {
                    if (rowNum > EXPORT_MAX_ROWS) {
                        sheet.createRow(rowNum).createCell(0)
                                .setCellValue("⚠ Limit of " + EXPORT_MAX_ROWS + " rows exceeded.");
                        break;
                    }
                    WalletLedgerDto detail = mapToLedgerDto(item);
                    Row row = sheet.createRow(rowNum++);
                    row.createCell(0).setCellValue(item.getCreatedAt() != null ? item.getCreatedAt().toString() : "");
                    row.createCell(1).setCellValue(item.getWallet().getUser().getUsername());
                    row.createCell(2).setCellValue(item.getWallet().getUser().getEmail());
                    row.createCell(3).setCellValue(detail.getTypeLabel());
                    row.createCell(4).setCellValue(detail.getDirectionLabel());
                    row.createCell(5).setCellValue(item.getAmount() != null ? item.getAmount() : 0L);
                    row.createCell(6).setCellValue(detail.getDescription());
                    row.createCell(7).setCellValue(detail.getReferenceLabel());
                    row.createCell(8).setCellValue(detail.getReferenceDetail());
                    row.createCell(9).setCellValue(item.getIdempotencyKey() != null ? item.getIdempotencyKey() : "");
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
        dto.setIdempotencyKey(e.getIdempotencyKey());
        if (e.getWallet() != null && e.getWallet().getUser() != null) {
            dto.setUserId(e.getWallet().getUser().getId());
            dto.setUsername(e.getWallet().getUser().getUsername());
            dto.setEmail(e.getWallet().getUser().getEmail());
        }
        auditDetailService.enrichLedger(dto, e);
        return dto;
    }

    private WalletHoldDto mapToHoldDto(WalletHoldEntity e) {
        WalletHoldDto dto = new WalletHoldDto();
        dto.setId(e.getId());
        if (e.getWallet() != null) {
            dto.setWalletId(e.getWallet().getId());
            if (e.getWallet().getUser() != null) {
                dto.setUserId(e.getWallet().getUser().getId());
                dto.setUsername(e.getWallet().getUser().getUsername());
                dto.setEmail(e.getWallet().getUser().getEmail());
            }
        }
        dto.setHoldType(e.getHoldType());
        dto.setAmount(e.getAmount());
        dto.setStatus(e.getStatus());
        dto.setRefType(e.getRefType());
        dto.setRefId(e.getRefId());
        dto.setCreatedAt(e.getCreatedAt());
        dto.setReleasedAt(e.getReleasedAt());
        auditDetailService.enrichHold(dto, e);
        return dto;
    }
}