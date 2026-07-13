package sopvn.demo.payment.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.payment.entity.DepositEventEntity;
import sopvn.demo.payment.entity.DepositOrderEntity;
import sopvn.demo.payment.repository.DepositEventRepository;
import sopvn.demo.payment.repository.DepositOrderRepository;

import java.util.ArrayList;
import java.util.List;

import java.time.LocalDateTime;

@Service
public class DepositOrderLifecycleService {

    public static final int PAYMENT_WINDOW_MINUTES = 15;

    private final DepositOrderRepository depositOrderRepository;
    private final DepositEventRepository depositEventRepository;

    public DepositOrderLifecycleService(DepositOrderRepository depositOrderRepository,
                                        DepositEventRepository depositEventRepository) {
        this.depositOrderRepository = depositOrderRepository;
        this.depositEventRepository = depositEventRepository;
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
        List<DepositOrderEntity> staleOrders =
                depositOrderRepository.findStalePendingOrdersForUpdate(userId, cutoff);
        if (staleOrders.isEmpty()) {
            return 0;
        }

        List<DepositEventEntity> events = new ArrayList<>(staleOrders.size());
        for (DepositOrderEntity order : staleOrders) {
            order.setStatus("EXPIRED");
            order.setCompletedAt(now);

            DepositEventEntity event = new DepositEventEntity();
            event.setDepositOrder(order);
            event.setEventType("STATUS_EXPIRED");
            event.setRawPayload("source=SYSTEM&reason=PAYMENT_WINDOW_EXCEEDED&windowMinutes="
                    + PAYMENT_WINDOW_MINUTES);
            event.setSignatureOk(Boolean.TRUE);
            event.setCreatedAt(now);
            events.add(event);
        }

        depositOrderRepository.saveAll(staleOrders);
        depositEventRepository.saveAll(events);
        return staleOrders.size();
    }

    public boolean mayStillBeConfirmed(String status) {
        return "PENDING".equalsIgnoreCase(status) || "EXPIRED".equalsIgnoreCase(status);
    }
}
