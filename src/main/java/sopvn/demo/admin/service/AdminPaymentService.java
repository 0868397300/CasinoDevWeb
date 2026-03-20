package sopvn.demo.admin.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import sopvn.demo.admin.dto.BalanceAdjustmentRequest;
import sopvn.demo.payment.entity.*;
import sopvn.demo.payment.repository.*;
import sopvn.demo.promo.service.PromotionRewardService;
import sopvn.demo.wallet.entity.WalletEntity;
import sopvn.demo.wallet.entity.WalletHoldEntity;
import sopvn.demo.wallet.entity.WalletLedgerEntryEntity;
import sopvn.demo.wallet.repository.WalletHoldRepository;
import sopvn.demo.wallet.repository.WalletLedgerEntryRepository;
import sopvn.demo.wallet.repository.WalletRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class AdminPaymentService {

    @Autowired private DepositOrderRepository depositRepository;
    @Autowired private WithdrawRequestRepository withdrawRepository;
    @Autowired private PayoutJobRepository payoutJobRepository;
    @Autowired private WalletHoldRepository walletHoldRepository;
    @Autowired private AdminWalletService adminWalletService; // Tái sử dụng để cộng tiền
    @Autowired private WalletRepository walletRepository;
    @Autowired private WalletLedgerEntryRepository ledgerRepository;
    @Autowired private PaymentGatewayConfigRepository configRepository;
    @Autowired private PromotionRewardService promotionRewardService;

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

    // Nút "Đồng bộ": Ép thành công (Mô phỏng VNPAY báo OK)
    @Transactional
    public void syncDepositManually(Long orderId, Long adminId) {
        DepositOrderEntity order = depositRepository.findById(orderId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn nạp"));

        if (!"PENDING".equals(order.getStatus())) {
            throw new RuntimeException("Chỉ có thể đồng bộ đơn đang chờ (PENDING)");
        }

        // 1. Cập nhật trạng thái đơn
        order.setStatus("SUCCESS");
        order.setCompletedAt(LocalDateTime.now());
        depositRepository.save(order);

        // 2. Tính toán số Chip thực nhận (Tỉ lệ 1:1000 hoặc theo Gói nạp)
        long chipToAdd = 0;
        if (order.getDepositPackage() != null) {
            // Nếu user chọn gói nạp -> Lấy chip của gói + chip bonus
            chipToAdd = order.getDepositPackage().getChipAmount() + 
                       (order.getDepositPackage().getBonusChip() != null ? order.getDepositPackage().getBonusChip() : 0);
        } else {
            // Nếu nhập số tiền tùy ý -> Chia 1000
            chipToAdd = order.getAmount().longValue() / 1000;
        }

        // 3. Lấy Ví của User và cộng tiền trực tiếp
        WalletEntity wallet = walletRepository.findByUserId(order.getUser().getId())
                .orElseThrow(() -> new RuntimeException("Không tìm thấy Ví của User này"));

        wallet.setAvailableBalance(wallet.getAvailableBalance() + chipToAdd);
        wallet.setLifetimeEarned(wallet.getLifetimeEarned() + chipToAdd);
        walletRepository.save(wallet);

        // 4. Ghi Lịch sử dòng tiền (Ledger) với TYPE = DEPOSIT (Cực kỳ quan trọng)
        WalletLedgerEntryEntity ledger = new WalletLedgerEntryEntity();
        ledger.setWallet(wallet);
        ledger.setType("DEPOSIT");       // Đánh dấu đây là đơn nạp
        ledger.setDirection("CREDIT");   // Cộng tiền
        ledger.setAmount(chipToAdd);
        ledger.setRefType("DEPOSIT_ORDER");
        ledger.setRefId(order.getId());
        ledger.setIdempotencyKey("DEP_SYNC_" + order.getOrderCode() + "_" + System.currentTimeMillis());
        ledger.setCreatedAt(LocalDateTime.now());
        ledgerRepository.save(ledger);

        // 5. Áp dụng khuyến mãi: nếu đơn có chọn promo cụ thể thì chỉ nhận promo đó.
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

    // Nút "Approve" (Duyệt)
    @Transactional
    public void approveWithdraw(Long requestId, Long adminId) {
        WithdrawRequestEntity req = withdrawRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy lệnh rút"));

        if (!"PENDING_REVIEW".equals(req.getStatus())) {
            throw new RuntimeException("Lệnh này không ở trạng thái chờ duyệt.");
        }

        // 1. Đổi trạng thái -> Đang Payout
        req.setStatus("APPROVED");
        req.setDecidedAt(LocalDateTime.now());
        withdrawRepository.save(req);

        // 2. Tạo Payout Job đẩy cho hệ thống Mock chạy
        PayoutJobEntity job = new PayoutJobEntity();
        job.setWithdrawRequest(req);
        job.setProvider("MOCK_GATEWAY");
        job.setStatus("CREATED");
        job.setRequestedAt(LocalDateTime.now());
        payoutJobRepository.save(job);
        
        // Ghi Audit (Sử dụng Entity AdminAction của bạn...)
    }

    // Nút "Reject" (Từ chối)
    @Transactional
    public void rejectWithdraw(Long requestId, Long adminId, String reason) {
        WithdrawRequestEntity req = withdrawRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy lệnh rút"));

        if (!"PENDING_REVIEW".equals(req.getStatus())) {
            throw new RuntimeException("Lệnh này không ở trạng thái chờ duyệt.");
        }

        // 1. Cập nhật Request
        req.setStatus("REJECTED");
        req.setNote(req.getNote() != null ? req.getNote() + " | Lý do từ chối: " + reason : "Lý do: " + reason);
        req.setDecidedAt(LocalDateTime.now());
        withdrawRepository.save(req);

        // 2. Tìm khoản Hold đang giữ tiền của lệnh này
        WalletHoldEntity hold = walletHoldRepository.findByRefTypeAndRefId("WITHDRAW_REQUEST", requestId)
                .orElseThrow(() -> new RuntimeException("Lỗi nghiêm trọng: Không tìm thấy khoản tiền Hold tương ứng để trả lại."));

        // 3. Trả lại tiền (Dùng hàm nhả Hold đã viết sẵn hôm qua)
        adminWalletService.releaseHoldManually(hold.getId(), adminId, "Từ chối lệnh rút ID: " + requestId + ". Lý do: " + reason);
    }
    
    
 // ==========================================
 // MODULE: PAYMENT CONFIGS
 // ==========================================

 public List<PaymentGatewayConfigEntity> getAllConfigs() {
     return configRepository.findAll();
 }

 @Transactional
 public void updateConfig(Long id, String merchantCode, String secret, String returnUrl, String ipnUrl, String mode) {
     PaymentGatewayConfigEntity config = configRepository.findById(id)
             .orElseThrow(() -> new RuntimeException("Không tìm thấy cấu hình cổng thanh toán này"));

     config.setMerchantCode(merchantCode);
     config.setSecret(secret);
     config.setReturnUrl(returnUrl);
     config.setIpnUrl(ipnUrl);
     
     if (mode != null && (mode.equals("SANDBOX") || mode.equals("PROD"))) {
         config.setMode(mode);
     }

     configRepository.save(config);
 }
}