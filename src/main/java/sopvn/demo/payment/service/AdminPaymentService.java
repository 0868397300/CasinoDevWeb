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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class AdminPaymentService {

    @Autowired private DepositOrderRepository depositRepository;
    @Autowired private WithdrawRequestRepository withdrawRepository;
    @Autowired private PayoutJobRepository payoutJobRepository;
    @Autowired private WalletHoldRepository walletHoldRepository;
    @Autowired private AdminWalletService adminWalletService;
    @Autowired private WalletRepository walletRepository;
    @Autowired private WalletLedgerEntryRepository ledgerRepository;
    @Autowired private PaymentGatewayConfigRepository configRepository;
    @Autowired private PromotionRewardService promotionRewardService;
    @Autowired private SupportNotificationService supportNotificationService;

    @PersistenceContext private EntityManager entityManager;

    // ==========================================
    // MODULE: DEPOSIT (NẠP)
    // ==========================================

    public Page<DepositOrderEntity> getDeposits(String keyword, String status, Pageable pageable) {
        return depositRepository.searchDeposits(keyword, status, pageable);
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
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn nạp #" + orderId));

        if (!"PENDING".equals(order.getStatus())) {
            throw new RuntimeException("Chỉ có thể đồng bộ đơn đang chờ (PENDING). Trạng thái hiện tại: " + order.getStatus());
        }

        // FIX: Key cố định, idempotent — không dùng currentTimeMillis()
        String idemKey = "DEP_SYNC_" + order.getOrderCode();

        // FIX: Guard chống double-credit — kiểm tra ledger trước khi cộng tiền
        if (ledgerRepository.existsByIdempotencyKey(idemKey)) {
            // Ledger đã tồn tại nhưng status vẫn PENDING → chỉ update status
            order.setStatus("SUCCESS");
            order.setCompletedAt(LocalDateTime.now());
            depositRepository.save(order);
            return;
        }

        // 1. Cập nhật trạng thái đơn
        order.setStatus("SUCCESS");
        order.setCompletedAt(LocalDateTime.now());
        depositRepository.save(order);

        // 2. Tính số Chip thực nhận
        long chipToAdd = calculateChipFromOrder(order);

        // 3. Lấy Ví của User và cộng tiền
        WalletEntity wallet = walletRepository.findByUserId(order.getUser().getId())
                .orElseThrow(() -> new RuntimeException("Không tìm thấy Ví của User này"));

        wallet.setAvailableBalance(wallet.getAvailableBalance() + chipToAdd);
        wallet.setLifetimeEarned(wallet.getLifetimeEarned() + chipToAdd);
        walletRepository.save(wallet);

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

        // 5. Áp dụng khuyến mãi
        long promoChip = 0L;
        if (order.getSelectedPromotion() != null && order.getSelectedPromotion().getId() != null) {
            promoChip = promotionRewardService.applySelectedDepositPromotion(order, wallet, order.getSelectedPromotion().getId());
        } else {
            promoChip = promotionRewardService.applyDepositPromotions(order, wallet);
        }
        if (promoChip > 0) {
            walletRepository.save(wallet);
        }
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
        WithdrawRequestEntity req = withdrawRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy lệnh rút #" + requestId));

        if (!"PENDING_REVIEW".equals(req.getStatus())) {
            throw new RuntimeException("Lệnh này không ở trạng thái chờ duyệt. Trạng thái hiện tại: " + req.getStatus());
        }

        // --- KIỂM SOÁT RỦI RO (RISK CONTROL) ---
        try {
            Long userId = req.getUser().getId();
            Number totalDepObj = (Number) entityManager.createQuery("SELECT SUM(d.amount) FROM DepositOrderEntity d WHERE d.user.id = :userId AND d.status = 'SUCCESS'")
                    .setParameter("userId", userId)
                    .getSingleResult();
            long totalDepositVnd = totalDepObj != null ? totalDepObj.longValue() : 0L;
            long totalDepositChip = totalDepositVnd / 1000;
            long withdrawAmount = req.getAmountChip() != null ? req.getAmountChip() : 0L;

            // Cảnh báo nếu: user nạp 0đ mà rút tiền, hoặc rút nhiều gấp 10 lần nạp
            if (withdrawAmount > 0 && (totalDepositChip == 0 || withdrawAmount > totalDepositChip * 10)) {
                String riskNote = String.format("[CẢNH BÁO RỦI RO: Tổng nạp %d CHIP nhưng rút %d CHIP]", totalDepositChip, withdrawAmount);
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
                "Lệnh rút #" + req.getId() + " đã được admin duyệt. Hệ thống đang chờ xác nhận đã chuyển khoản.",
                "{\"withdrawRequestId\":" + req.getId() + "}");
    }

    @Transactional
    public void rejectWithdraw(Long requestId, Long adminId, String reason) {
        WithdrawRequestEntity req = withdrawRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy lệnh rút #" + requestId));

        if (!"PENDING_REVIEW".equals(req.getStatus())) {
            throw new RuntimeException("Lệnh này không ở trạng thái chờ duyệt.");
        }

        req.setStatus("REJECTED");
        req.setNote(req.getNote() != null
                ? req.getNote() + " | Lý do từ chối: " + reason
                : "Lý do: " + reason);
        req.setDecidedAt(LocalDateTime.now());
        withdrawRepository.save(req);

        WalletHoldEntity hold = walletHoldRepository.findByRefTypeAndRefId("WITHDRAW_REQUEST", requestId)
                .orElseThrow(() -> new RuntimeException(
                        "Lỗi nghiêm trọng: Không tìm thấy khoản tiền Hold tương ứng (WITHDRAW_REQUEST #" + requestId + ")"));

        adminWalletService.releaseHoldManually(hold.getId(), adminId,
                "Từ chối lệnh rút ID: " + requestId + ". Lý do: " + reason);

        supportNotificationService.notifyUser(req.getUser().getId(),
                "WITHDRAW_REJECTED",
                "Lệnh rút bị từ chối",
                "Lệnh rút #" + req.getId() + " đã bị từ chối. Lý do: " + reason,
                "{\"withdrawRequestId\":" + req.getId() + "}");
    }

    /**
     * Giả lập Bank chuyển tiền thành công (webhook mock).
     * FIX: Idempotency key cho ledger phải cố định theo requestId, KHÔNG dùng timestamp.
     */
    @Transactional
    public void simulateWebhookBankSuccess(Long requestId) {
        WithdrawRequestEntity req = withdrawRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy lệnh rút #" + requestId));

        if ("PAID".equals(req.getStatus())) {
            throw new RuntimeException("Lệnh rút này đã được xử lý hoàn tất rồi.");
        }
        if (!"APPROVED".equals(req.getStatus())) {
            throw new RuntimeException("Lệnh rút chưa được duyệt hoặc ở trạng thái không hợp lệ: " + req.getStatus());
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
        }

        WalletHoldEntity hold = walletHoldRepository.findByRefTypeAndRefId("WITHDRAW_REQUEST", requestId)
                .orElseThrow(() -> new RuntimeException(
                        "Không tìm thấy khoản Hold cho WITHDRAW_REQUEST #" + requestId));
        hold.setStatus("CONSUMED");
        hold.setReleasedAt(LocalDateTime.now());
        walletHoldRepository.save(hold);

        WalletEntity wallet = walletRepository.findByUserId(req.getUser().getId())
                .orElseThrow(() -> new RuntimeException("Không tìm thấy ví của User"));

        if (wallet.getHeldBalance() < hold.getAmount()) {
            throw new RuntimeException("Lỗi dữ liệu: heldBalance (" + wallet.getHeldBalance()
                    + ") không đủ để trừ khoản hold " + hold.getAmount());
        }
        wallet.setHeldBalance(wallet.getHeldBalance() - hold.getAmount());
        walletRepository.save(wallet);

        // Không tạo thêm DEBIT ledger ở bước PAID nữa.
        // Available balance đã bị trừ ngay lúc tạo lệnh rút bằng ledger WITHDRAW_HOLD.
        supportNotificationService.notifyUser(req.getUser().getId(),
                "WITHDRAW_PAID",
                "Lệnh rút đã hoàn tất",
                "Lệnh rút #" + req.getId() + " đã được xác nhận chuyển khoản thành công.",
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
            List<Long> userIds = requests.stream()
                    .map(r -> r.getUser().getId())
                    .distinct()
                    .collect(Collectors.toList());

            List<Object[]> stats = entityManager.createQuery(
                    "SELECT d.user.id, SUM(d.amount) FROM DepositOrderEntity d WHERE d.user.id IN :userIds AND d.status = 'SUCCESS' GROUP BY d.user.id",
                    Object[].class)
                    .setParameter("userIds", userIds)
                    .getResultList();

            Map<Long, Long> userTotalDeposits = new HashMap<>();
            for (Object[] stat : stats) {
                userTotalDeposits.put(((Number) stat[0]).longValue(), ((Number) stat[1]).longValue());
            }

            for (WithdrawRequestEntity req : requests) {
                long totalDepositVnd = userTotalDeposits.getOrDefault(req.getUser().getId(), 0L);
                long totalDepositChip = totalDepositVnd / 1000;
                long withdrawAmount = req.getAmountChip() != null ? req.getAmountChip() : 0L;

                if (withdrawAmount > 0 && (totalDepositChip == 0 || withdrawAmount > totalDepositChip * 10)) {
                    warnings.put(req.getId(), String.format("Nạp %d - Rút %d", totalDepositChip, withdrawAmount));
                }
            }
        } catch (Exception e) {
            // Bỏ qua lỗi query để không ảnh hưởng đến luồng chính
        }
        return warnings;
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
                .orElseThrow(() -> new RuntimeException("Không tìm thấy cấu hình cổng thanh toán #" + id));

        if (merchantCode == null || merchantCode.isBlank()) {
            throw new RuntimeException("Merchant Code không được để trống.");
        }
        if (secret == null || secret.isBlank()) {
            throw new RuntimeException("Secret Key không được để trống.");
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
    // PRIVATE HELPERS
    // ==========================================

    private long calculateChipFromOrder(DepositOrderEntity order) {
        if (order.getDepositPackage() != null) {
            long chip = order.getDepositPackage().getChipAmount() != null
                    ? order.getDepositPackage().getChipAmount() : 0L;
            long bonus = order.getDepositPackage().getBonusChip() != null
                    ? order.getDepositPackage().getBonusChip() : 0L;
            return chip + bonus;
        }
        // Tùy chỉnh: chia 1000 (1 VND = 0.001 chip, 1000 VND = 1 chip)
        return order.getAmount().longValue() / 1000L;
    }
}