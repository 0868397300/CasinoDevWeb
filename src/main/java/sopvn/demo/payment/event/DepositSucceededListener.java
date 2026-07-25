package sopvn.demo.payment.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import sopvn.demo.payment.service.DepositPromotionSettlementService;

/**
 * Listener luôn nuốt lỗi nghiệp vụ khuyến mãi sau khi đã ghi log/event.
 * Không được phép trả HTTP 500 cho trang VNPAY return vì giao dịch nạp gốc đã commit.
 */
@Component
public class DepositSucceededListener {

    private static final Logger log = LoggerFactory.getLogger(DepositSucceededListener.class);

    private final DepositPromotionSettlementService settlementService;

    public DepositSucceededListener(DepositPromotionSettlementService settlementService) {
        this.settlementService = settlementService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onDepositSucceeded(DepositSucceededEvent event) {
        if (event == null || event.orderCode() == null || event.orderCode().isBlank()) {
            return;
        }
        try {
            settlementService.settleSelectedPromotion(event.orderCode());
        } catch (Exception ex) {
            log.error("Không thể cộng khuyến mãi cho đơn nạp {}", event.orderCode(), ex);
            try {
                settlementService.recordFailure(event.orderCode(), ex);
            } catch (Exception logEx) {
                log.error("Không thể ghi sự kiện lỗi khuyến mãi cho đơn nạp {}", event.orderCode(), logEx);
            }
        }
    }
}
