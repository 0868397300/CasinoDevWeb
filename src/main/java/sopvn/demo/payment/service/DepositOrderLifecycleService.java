package sopvn.demo.payment.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.payment.repository.DepositOrderRepository;

import java.time.LocalDateTime;

@Service
public class DepositOrderLifecycleService {

    public static final int PAYMENT_WINDOW_MINUTES = 15;

    private final DepositOrderRepository depositOrderRepository;

    public DepositOrderLifecycleService(DepositOrderRepository depositOrderRepository) {
        this.depositOrderRepository = depositOrderRepository;
    }

    @Transactional
    public int expireStalePendingOrdersForUser(Long userId) {
        if (userId == null) {
            return 0;
        }
        return expire(userId);
    }

    @Transactional
    public int expireAllStalePendingOrders() {
        return expire(null);
    }

    @Scheduled(fixedDelay = 60_000L, initialDelay = 60_000L)
    @Transactional
    public void expireStalePendingOrdersOnSchedule() {
        expire(null);
    }

    private int expire(Long userId) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime cutoff = now.minusMinutes(PAYMENT_WINDOW_MINUTES);
        return depositOrderRepository.expireStalePendingOrders(userId, cutoff, now);
    }

    public boolean mayStillBeConfirmed(String status) {
        return "PENDING".equalsIgnoreCase(status) || "EXPIRED".equalsIgnoreCase(status);
    }
}
