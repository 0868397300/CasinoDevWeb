package sopvn.demo.payment.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import sopvn.demo.payment.service.DepositVipPointService;

@Component
public class DepositVipPointListener {

    private static final Logger log = LoggerFactory.getLogger(DepositVipPointListener.class);
    private final DepositVipPointService vipPointService;

    public DepositVipPointListener(DepositVipPointService vipPointService) {
        this.vipPointService = vipPointService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onDepositSucceeded(DepositSucceededEvent event) {
        if (event == null || event.orderCode() == null || event.orderCode().isBlank()) return;
        try {
            vipPointService.grantForSuccessfulOrder(event.orderCode());
        } catch (Exception ex) {
            // Không được rollback CHIP nạp thật nếu riêng phần điểm VIP gặp lỗi cấu hình.
            log.error("Không thể cộng điểm VIP cho đơn nạp {}", event.orderCode(), ex);
        }
    }
}
