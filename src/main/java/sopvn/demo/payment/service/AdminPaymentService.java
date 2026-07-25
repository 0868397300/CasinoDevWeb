package sopvn.demo.payment.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import sopvn.demo.payment.entity.*;
import sopvn.demo.payment.repository.*;
import sopvn.demo.promo.service.PromotionRewardService;
import sopvn.demo.wallet.entity.WalletEntity;
import sopvn.demo.wallet.entity.WalletHoldEntity;
import sopvn.demo.wallet.entity.WalletLedgerEntryEntity;
import sopvn.demo.wallet.repository.WalletHoldRepository;
import sopvn.demo.wallet.repository.WalletLedgerEntryRepository;
import sopvn.demo.wallet.repository.WalletRepository;
import sopvn.demo.wallet.service.AdminWalletService;
import sopvn.demo.support.service.SupportNotificationService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class AdminPaymentService {

    @Autowired private DepositOrderRepository depositRepository;
    @Autowired private WithdrawRequestRepository withdrawRepository;
    @Autowired private PayoutJobRepository payoutJobRepository;
    @Autowired private PayoutEventRepository payoutEventRepository;
    @Autowired private WalletHoldRepository walletHoldRepository;
    @Autowired private AdminWalletService adminWalletService;
    @Autowired private WalletRepository walletRepository;
    @Autowired private WalletLedgerEntryRepository ledgerRepository;
    @Autowired private PaymentGatewayConfigRepository configRepository;
    @Autowired private PromotionRewardService promotionRewardService;
    @Autowired private SupportNotificationService supportNotificationService;
    @Autowired private DepositOrderLifecycleService depositOrderLifecycleService;
    @Autowired private DepositEventRepository depositEventRepository;

    @PersistenceContext private EntityManager entityManager;

    // ==========================================
    // MODULE: DEPOSIT (NẠP)
    // ==========================================

    @Transactional
    public Page<DepositOrderEntity> getDeposits(String keyword, String status, Pageable pageable) {
        depositOrderLifecycleService.expireAllStalePendingOrders();
        return depositRepository.searchDeposits(keyword, status, null, null, pageable);
    }

    @Transactional
    public Page<DepositOrderEntity> getDeposits(String keyword, String status, Long packageId, Long promotionId, Pageable pageable) {
        depositOrderLifecycleService.expireAllStalePendingOrders();
        return depositRepository.searchDeposits(keyword, status, packageId, promotionId, pageable);
    }

    public Long getPendingDepositCount() {
        return depositRepository.countByStatus("PENDING");
    }

    public BigDecimal getTotalDepositToday() {
        return depositRepository.sumTotalDepositToday();
    }

    /**
     * Nút "Đồng bộ": Admin ép thành công đơn nạp đang PENDING.
     * FIX: Idempotency key phải cố định theo orderCode, KHÔNG dùng timestamp.
     *      Nếu ledger đã tồn tại (đã sync trước đó), bỏ qua để tránh cộng chip 2 lần.
     */
    @Transactional
    public void syncDepositManually(Long orderId, Long adminId) {
        DepositOrderEntity order = depositRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Deposit order #" + orderId + " not found"));

        if (!"PENDING".equals(order.getStatus()) && !"EXPIRED".equals(order.getStatus())) {
            throw new RuntimeException("Only PENDING or EXPIRED deposit orders can be synchronized after reconciliation. Current status: " + order.getStatus());
        }

        // FIX: Key cố định, idempotent — không dùng currentTimeMillis()
        String idemKey = "DEP_SYNC_" + order.getOrderCode();

        // Guard chống double-credit theo cả idempotency key và ref của đơn nạp.
        // Nhờ vậy callback VNPAY và thao tác admin không thể cộng CHIP hai lần.
        boolean depositAlreadyCredited = ledgerRepository.existsByIdempotencyKey(idemKey)
                || ledgerRepository.existsByTypeAndDirectionAndRefTypeAndRefId(
                        "DEPOSIT", "CREDIT", "DEPOSIT_ORDER", order.getId());
        if (depositAlreadyCredited) {
            order.setStatus("SUCCESS");
            order.setCompletedAt(LocalDateTime.now(ZoneOffset.UTC));
            depositRepository.save(order);

            // Trường hợp trạng thái cần sửa nhưng bút toán gốc đã tồn tại: chỉ áp dụng
            // đúng khuyến mãi người chơi đã chọn; service khuyến mãi có idempotency riêng.
            WalletEntity repairedWallet = walletRepository.findByUserId(order.getUser().getId())
                    .orElseThrow(() -> new RuntimeException("Wallet not found for this user"));
            applySelectedPromotionIfAny(order, repairedWallet);
            walletRepository.save(repairedWallet);

            logDepositStatusEvent(order, "STATUS_SUCCESS_MANUAL", adminId,
                    "ALREADY_CREDITED_STATUS_REPAIRED");
            return;
        }

        // 1. Cập nhật trạng thái đơn
        order.setStatus("SUCCESS");
        order.setCompletedAt(LocalDateTime.now(ZoneOffset.UTC));
        depositRepository.save(order);

        // 2. Tính số Chip thực nhận
        long chipToAdd = calculateChipFromOrder(order);

        // 3. Lấy Ví của User và cộng tiền
        WalletEntity wallet = walletRepository.findByUserId(order.getUser().getId())
                .orElseThrow(() -> new RuntimeException("Wallet not found for this user"));

        wallet.setAvailableBalance(wallet.getAvailableBalance() + chipToAdd);
        wallet.setLifetimeEarned(wallet.getLifetimeEarned() + chipToAdd);
        
        // Thực thi cập nhật ví ngay lập tức để SQL Server sinh ra rowversion (rv) mới, sau đó refresh đối tượng Java
        walletRepository.saveAndFlush(wallet);
        entityManager.refresh(wallet);

        // 4. Ghi Ledger với idempotency key cố định
        WalletLedgerEntryEntity ledger = new WalletLedgerEntryEntity();
        ledger.setWallet(wallet);
        ledger.setType("DEPOSIT");
        ledger.setDirection("CREDIT");
        ledger.setAmount(chipToAdd);
        ledger.setRefType("DEPOSIT_ORDER");
        ledger.setRefId(order.getId());
        ledger.setIdempotencyKey(idemKey); // FIX: key cố định
        ledger.setCreatedAt(LocalDateTime.now());
        ledgerRepository.save(ledger);

        // 5. Chỉ áp dụng đúng khuyến mãi đã lưu trong selected_promotion_id.
        // Nếu người chơi chọn "Không dùng khuyến mãi" thì tuyệt đối không tự gán chương trình khác.
        applySelectedPromotionIfAny(order, wallet);

        // 6. Lưu Ví của User lần cuối cùng tại cuối Transaction để ghi nhận toàn bộ số dư đã tích lũy (bao gồm cả khuyến mãi)
        walletRepository.save(wallet);
        logDepositStatusEvent(order, "STATUS_SUCCESS_MANUAL", adminId, "ADMIN_RECONCILIATION");
    }

    private void applySelectedPromotionIfAny(DepositOrderEntity order, WalletEntity wallet) {
        if (order.getSelectedPromotion() != null && order.getSelectedPromotion().getId() != null) {
            promotionRewardService.applySelectedDepositPromotion(
                    order, wallet, order.getSelectedPromotion().getId());
        }
    }

    private void logDepositStatusEvent(DepositOrderEntity order,
                                       String eventType,
                                       Long adminId,
                                       String reason) {
        DepositEventEntity event = new DepositEventEntity();
        event.setDepositOrder(order);
        event.setEventType(eventType);
        event.setRawPayload("source=ADMIN&adminId=" + (adminId == null ? "UNKNOWN" : adminId)
                + "&reason=" + reason);
        event.setSignatureOk(Boolean.TRUE);
        event.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
        depositEventRepository.save(event);
    }

    // ==========================================
    // MODULE: WITHDRAW (RÚT)
    // ==========================================

    public Page<WithdrawRequestEntity> getWithdraws(String keyword, String status, Pageable pageable) {
        return withdrawRepository.searchWithdraws(keyword, status, pageable);
    }

    public Long getPendingWithdrawCount() {
        return withdrawRepository.countByStatus("PENDING_REVIEW");
    }

    @Transactional
    public void approveWithdraw(Long requestId, Long adminId) {
        WithdrawRequestEntity req = withdrawRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new RuntimeException("Withdrawal request #" + requestId + " not found"));

        if (!"PENDING_REVIEW".equals(req.getStatus())) {
            throw new RuntimeException("Withdrawal request is not in PENDING_REVIEW status. Current status: " + req.getStatus());
        }

        // --- KIỂM SOÁT RỦI RO (RISK CONTROL) ---
        try {
            Long userId = req.getUser().getId();
            long totalDepositChip = totalCreditedDepositChip(userId);
            long withdrawAmount = req.getAmountChip() != null ? req.getAmountChip() : 0L;

            // Cảnh báo nếu: user nạp 0đ mà rút tiền, hoặc rút nhiều gấp 10 lần nạp
            if (withdrawAmount > 0 && (totalDepositChip == 0 || withdrawAmount > totalDepositChip * 10)) {
                String riskNote = String.format("[RISK WARNING: Total deposit %d CHIP but withdraw %d CHIP]", totalDepositChip, withdrawAmount);
                req.setNote((req.getNote() != null ? req.getNote() + " | " : "") + riskNote);
            }
        } catch (Exception e) {}

        req.setStatus("APPROVED");
        req.setDecidedAt(LocalDateTime.now());
        withdrawRepository.save(req);

        // Tạo Payout Job
        PayoutJobEntity job = new PayoutJobEntity();
        job.setWithdrawRequest(req);
        job.setProvider("MOCK_GATEWAY");
        job.setStatus("CREATED");
        job.setRequestedAt(LocalDateTime.now());
        payoutJobRepository.save(job);

        supportNotificationService.notifyUser(req.getUser().getId(),
                "WITHDRAW_APPROVED",
                "Lệnh rút đã được duyệt",
                "Lệnh rút #" + req.getId() + " đã được duyệt và đang chờ xác nhận chuyển khoản ngân hàng.",
                "{\"withdrawRequestId\":" + req.getId() + "}");
    }

    @Transactional
    public void rejectWithdraw(Long requestId, Long adminId, String reason) {
        WithdrawRequestEntity req = withdrawRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new RuntimeException("Withdrawal request #" + requestId + " not found"));

        if (!"PENDING_REVIEW".equals(req.getStatus())) {
            throw new RuntimeException("Withdrawal request is not in PENDING_REVIEW status.");
        }

        req.setStatus("REJECTED");
        req.setNote(req.getNote() != null
                ? req.getNote() + " | Rejection reason: " + reason
                : "Reason: " + reason);
        req.setDecidedAt(LocalDateTime.now());
        withdrawRepository.save(req);

        WalletHoldEntity hold = walletHoldRepository.findByRefTypeAndRefId("WITHDRAW_REQUEST", requestId)
                .orElseThrow(() -> new RuntimeException(
                        "Critical error: Corresponding held funds not found (WITHDRAW_REQUEST #" + requestId + ")"));

        adminWalletService.releaseHoldManually(hold.getId(), adminId,
                "Rejected withdrawal request ID: " + requestId + ". Reason: " + reason);

        supportNotificationService.notifyUser(req.getUser().getId(),
                "WITHDRAW_REJECTED",
                "Lệnh rút đã bị từ chối",
                "Lệnh rút #" + req.getId() + " đã bị từ chối. Lý do: " + reason + ". CHIP giữ đã được hoàn về ví.",
                "{\"withdrawRequestId\":" + req.getId() + "}");
    }

    @Transactional
    public void simulateWebhookBankSuccess(Long requestId) {
        WithdrawRequestEntity req = withdrawRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new RuntimeException("Withdrawal request #" + requestId + " not found"));

        if ("PAID".equals(req.getStatus())) {
            throw new RuntimeException("This withdrawal request has already been processed.");
        }
        if (!"APPROVED".equals(req.getStatus())) {
            throw new RuntimeException("Withdrawal request has not been approved or is in an invalid state: " + req.getStatus());
        }

        // Nếu hệ thống cũ đã ghi ledger hoàn tất thì chỉ update status để tránh trừ kép.
        String legacyFinalKey = "WD_BANK_PAID_" + requestId;
        if (ledgerRepository.existsByIdempotencyKey(legacyFinalKey)) {
            req.setStatus("PAID");
            req.setDecidedAt(LocalDateTime.now());
            withdrawRepository.save(req);
            return;
        }

        req.setStatus("PAID");
        req.setDecidedAt(LocalDateTime.now());
        withdrawRepository.save(req);

        PayoutJobEntity job = payoutJobRepository.findByWithdrawRequestId(requestId).orElse(null);
        if (job != null) {
            job.setStatus("PAID");
            job.setCompletedAt(LocalDateTime.now());
            payoutJobRepository.save(job);

            // Log event thành công
            PayoutEventEntity event = new PayoutEventEntity();
            event.setPayoutJob(job);
            event.setEventType("PAYOUT_SUCCESS");
            event.setRawPayload("{\"status\":\"SUCCESS\",\"amount\":" + req.getAmountChip() + ",\"bank\":\"" + req.getBankName() + "\",\"account\":\"" + req.getBankAccountNo() + "\",\"txNo\":\"TX_" + System.currentTimeMillis() + "\"}");
            event.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
            payoutEventRepository.save(event);
        }

        WalletHoldEntity hold = walletHoldRepository.findByRefTypeAndRefId("WITHDRAW_REQUEST", requestId)
                .orElseThrow(() -> new RuntimeException(
                        "Held funds not found for WITHDRAW_REQUEST #" + requestId));
        hold.setStatus("CONSUMED");
        hold.setReleasedAt(LocalDateTime.now());
        walletHoldRepository.save(hold);

        WalletEntity wallet = walletRepository.findByUserId(req.getUser().getId())
                .orElseThrow(() -> new RuntimeException("Wallet not found for this user"));

        if (wallet.getHeldBalance() < hold.getAmount()) {
            throw new RuntimeException("Data error: heldBalance (" + wallet.getHeldBalance()
                    + ") is insufficient to deduct hold amount " + hold.getAmount());
        }
        wallet.setHeldBalance(wallet.getHeldBalance() - hold.getAmount());
        walletRepository.save(wallet);

        // Không tạo thêm DEBIT ledger ở bước PAID nữa.
        // Available balance đã bị trừ ngay lúc tạo lệnh rút bằng ledger WITHDRAW_HOLD.
        supportNotificationService.notifyUser(req.getUser().getId(),
                "WITHDRAW_PAID",
                "Rút tiền hoàn tất",
                "Lệnh rút #" + req.getId() + " đã chuyển khoản thành công.",
                "{\"withdrawRequestId\":" + req.getId() + "}");
    }

    @Transactional
    public void simulateWebhookBankFailure(Long requestId, String reason) {
        WithdrawRequestEntity req = withdrawRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new RuntimeException("Withdrawal request #" + requestId + " not found"));

        if (!"APPROVED".equals(req.getStatus())) {
            throw new RuntimeException("Withdrawal request has not been approved or is in an invalid state to report failure.");
        }

        // Cập nhật PayoutJob sang FAILED
        PayoutJobEntity job = payoutJobRepository.findByWithdrawRequestId(requestId).orElse(null);
        if (job != null) {
            job.setStatus("FAILED");
            job.setCompletedAt(LocalDateTime.now());
            payoutJobRepository.save(job);

            // Log event lỗi
            PayoutEventEntity event = new PayoutEventEntity();
            event.setPayoutJob(job);
            event.setEventType("PAYOUT_FAILED");
            event.setRawPayload("{\"status\":\"FAILED\",\"errorCode\":\"GATEWAY_REJECTED\",\"errorMsg\":\"" + reason + "\",\"timestamp\":" + System.currentTimeMillis() + "}");
            event.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
            payoutEventRepository.save(event);
        }

        // Hoàn tiền cho User nếu Payout bị lỗi (Giải phóng số dư đóng băng trả về khả dụng)
        WalletHoldEntity hold = walletHoldRepository.findByRefTypeAndRefId("WITHDRAW_REQUEST", requestId)
                .orElse(null);

        if (hold != null && "HELD".equals(hold.getStatus())) {
            // Giải phóng hold, cộng lại số tiền vào Available Balance
            WalletEntity wallet = walletRepository.findByUserId(req.getUser().getId())
                    .orElseThrow(() -> new RuntimeException("Wallet not found for this user"));

            long holdAmount = hold.getAmount();
            wallet.setHeldBalance(Math.max(0L, wallet.getHeldBalance() - holdAmount));
            wallet.setAvailableBalance(wallet.getAvailableBalance() + holdAmount);
            walletRepository.save(wallet);

            hold.setStatus("RELEASED");
            hold.setReleasedAt(LocalDateTime.now());
            walletHoldRepository.save(hold);

            // Tạo Ledger ghi nhận hoàn trả số dư bị lỗi
            WalletLedgerEntryEntity ledger = new WalletLedgerEntryEntity();
            ledger.setWallet(wallet);
            ledger.setType("WITHDRAW_REFUND");
            ledger.setDirection("CREDIT");
            ledger.setAmount(holdAmount);
            ledger.setRefType("WITHDRAW_REQUEST");
            ledger.setRefId(requestId);
            ledger.setIdempotencyKey("WD_REFUND_" + requestId);
            ledger.setCreatedAt(LocalDateTime.now());
            ledgerRepository.save(ledger);
        }

        req.setStatus("FAILED");
        req.setNote((req.getNote() != null ? req.getNote() + " | " : "") + "Payout error: " + reason);
        req.setDecidedAt(LocalDateTime.now());
        withdrawRepository.save(req);

        supportNotificationService.notifyUser(req.getUser().getId(),
                "WITHDRAW_FAILED",
                "Chuyển khoản rút tiền thất bại - Đã hoàn CHIP",
                "Lệnh rút #" + req.getId() + " gặp lỗi chuyển khoản (" + reason + "). " + (hold != null ? hold.getAmount() : 0) + " CHIP đã được hoàn về số dư khả dụng.",
                "{\"withdrawRequestId\":" + req.getId() + "}");
    }

    /**
     * Tính toán cảnh báo rủi ro (Nạp ít/Rút nhiều) cho danh sách lệnh rút.
     * Dùng để hiển thị ngay trên giao diện trước khi duyệt.
     */
    public Map<Long, String> calculateRiskWarnings(List<WithdrawRequestEntity> requests) {
        Map<Long, String> warnings = new HashMap<>();
        if (requests == null || requests.isEmpty()) return warnings;

        try {
            Map<Long, Long> userTotalDeposits = new HashMap<>();
            for (WithdrawRequestEntity req : requests) {
                Long userId = req.getUser().getId();
                long totalDepositChip = userTotalDeposits.computeIfAbsent(
                        userId,
                        this::totalCreditedDepositChip
                );
                long withdrawAmount = req.getAmountChip() != null ? req.getAmountChip() : 0L;

                if (withdrawAmount > 0 && (totalDepositChip == 0 || withdrawAmount > totalDepositChip * 10)) {
                    warnings.put(req.getId(), String.format("Nạp %d CHIP - Rút %d CHIP", totalDepositChip, withdrawAmount));
                }
            }
        } catch (Exception e) {
            // Bỏ qua lỗi query để không ảnh hưởng đến luồng chính
        }
        return warnings;
    }

    /**
     * Tổng CHIP thực tế đã cộng từ các đơn nạp. Đọc ledger thay vì suy ra từ
     * amount/1.000 để không sai khi gói nạp có chip_amount hoặc bonus riêng.
     */
    private long totalCreditedDepositChip(Long userId) {
        if (userId == null) return 0L;
        Object value = entityManager.createNativeQuery("""
                SELECT COALESCE(SUM(le.amount), 0)
                FROM wallet.wallet_ledger_entries le
                INNER JOIN wallet.wallets w ON w.id = le.wallet_id
                WHERE w.user_id = ?
                  AND le.direction = N'CREDIT'
                  AND le.ref_type = N'DEPOSIT_ORDER'
                """)
                .setParameter(1, userId)
                .getSingleResult();
        return value == null ? 0L : ((Number) value).longValue();
    }

    // ==========================================
    // MODULE: PAYMENT CONFIGS
    // ==========================================

    public List<PaymentGatewayConfigEntity> getAllConfigs() {
        return configRepository.findAll();
    }

    @Transactional
    public void updateConfig(Long id, String merchantCode, String secret,
                             String returnUrl, String ipnUrl, String mode) {
        PaymentGatewayConfigEntity config = configRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Payment gateway configuration #" + id + " not found"));

        if (merchantCode == null || merchantCode.isBlank()) {
            throw new RuntimeException("Merchant Code cannot be empty.");
        }
        if (secret == null || secret.isBlank()) {
            throw new RuntimeException("Secret Key cannot be empty.");
        }

        config.setMerchantCode(merchantCode.trim());
        config.setSecret(secret.trim());
        config.setReturnUrl(returnUrl != null ? returnUrl.trim() : config.getReturnUrl());
        config.setIpnUrl(ipnUrl != null ? ipnUrl.trim() : config.getIpnUrl());

        if (mode != null && (mode.equals("SANDBOX") || mode.equals("PROD"))) {
            config.setMode(mode);
        }

        configRepository.save(config);
    }

    // ==========================================
    // MODULE: PAYOUT SIMULATION
    // ==========================================

    public Page<PayoutJobEntity> getPayoutJobs(String keyword, String status, org.springframework.data.domain.Pageable pageable) {
        return payoutJobRepository.searchPayoutJobs(keyword, status, pageable);
    }

    public List<PayoutEventEntity> getPayoutEvents(Long jobId) {
        return payoutEventRepository.findByPayoutJobIdOrderByCreatedAtDesc(jobId);
    }

    // ==========================================
    // PRIVATE HELPERS
    // ==========================================

    private long calculateChipFromOrder(DepositOrderEntity order) {
        DepositPackageEntity depositPackage = order.getDepositPackage();
        long baseChip = DepositChipCalculator.resolveBaseChip(
                order.getAmount(),
                depositPackage == null ? null : depositPackage.getChipAmount());
        long packageBonus = depositPackage == null || depositPackage.getBonusChip() == null
                ? 0L
                : depositPackage.getBonusChip();
        long paymentBonus = DepositChipCalculator.automaticBonusChip(baseChip);
        return baseChip + packageBonus + paymentBonus;
    }
}