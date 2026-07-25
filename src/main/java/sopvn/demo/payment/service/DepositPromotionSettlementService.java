package sopvn.demo.payment.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.payment.entity.DepositEventEntity;
import sopvn.demo.payment.entity.DepositOrderEntity;
import sopvn.demo.payment.repository.DepositEventRepository;
import sopvn.demo.payment.repository.DepositOrderRepository;
import sopvn.demo.promo.service.PromotionRewardService;
import sopvn.demo.wallet.entity.WalletEntity;
import sopvn.demo.wallet.repository.WalletRepository;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

/**
 * Đồng bộ phần thưởng khuyến mãi trong transaction độc lập.
 *
 * Transaction nạp tiền gốc phải commit trước. Nhờ vậy, kể cả promotion_claims
 * hoặc ledger BONUS gặp lỗi schema/rule, đơn nạp và CHIP gốc vẫn giữ SUCCESS.
 */
@Service
public class DepositPromotionSettlementService {

    private final DepositOrderRepository depositOrderRepository;
    private final WalletRepository walletRepository;
    private final PromotionRewardService promotionRewardService;
    private final DepositEventRepository depositEventRepository;

    public DepositPromotionSettlementService(DepositOrderRepository depositOrderRepository,
                                             WalletRepository walletRepository,
                                             PromotionRewardService promotionRewardService,
                                             DepositEventRepository depositEventRepository) {
        this.depositOrderRepository = depositOrderRepository;
        this.walletRepository = walletRepository;
        this.promotionRewardService = promotionRewardService;
        this.depositEventRepository = depositEventRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void settleSelectedPromotion(String orderCode) {
        if (orderCode == null || orderCode.isBlank()) {
            return;
        }

        DepositOrderEntity order = depositOrderRepository
                .findDetailedByOrderCodeForUpdate(orderCode.trim())
                .orElse(null);
        if (order == null
                || !"SUCCESS".equalsIgnoreCase(order.getStatus())
                || order.getSelectedPromotion() == null
                || order.getSelectedPromotion().getId() == null) {
            return;
        }

        WalletEntity wallet = walletRepository.findByUserIdForUpdate(order.getUser().getId())
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy ví để cộng CHIP khuyến mãi."));

        long grantedChip = promotionRewardService.applySelectedDepositPromotion(
                order,
                wallet,
                order.getSelectedPromotion().getId()
        );

        if (grantedChip > 0L) {
            walletRepository.save(wallet);
            logEvent(order, "PROMOTION_APPLIED",
                    "promotionId=" + order.getSelectedPromotion().getId()
                            + "&grantedChip=" + grantedChip);
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(String orderCode, Exception exception) {
        if (orderCode == null || orderCode.isBlank()) {
            return;
        }
        DepositOrderEntity order = depositOrderRepository.findDetailedByOrderCode(orderCode.trim()).orElse(null);
        if (order == null) {
            return;
        }

        String message = exception == null || exception.getMessage() == null
                ? "UNKNOWN_PROMOTION_SETTLEMENT_ERROR"
                : exception.getMessage().replace('\r', ' ').replace('\n', ' ').trim();
        if (message.length() > 1200) {
            message = message.substring(0, 1200);
        }
        logEvent(order, "PROMOTION_APPLY_FAILED", "message=" + message);
    }

    private void logEvent(DepositOrderEntity order, String eventType, String payload) {
        DepositEventEntity event = new DepositEventEntity();
        event.setDepositOrder(order);
        event.setEventType(eventType);
        event.setRawPayload(payload);
        event.setSignatureOk(Boolean.TRUE);
        event.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
        depositEventRepository.save(event);
    }
}
