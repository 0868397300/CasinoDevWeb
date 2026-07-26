package sopvn.demo.payment.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.payment.entity.DepositEventEntity;
import sopvn.demo.payment.entity.DepositOrderEntity;
import sopvn.demo.payment.repository.DepositEventRepository;
import sopvn.demo.payment.repository.DepositOrderRepository;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

@Service
public class DepositVipPointService {

    public static final String EVENT_TYPE = "VIP_POINTS_GRANTED";

    private final DepositOrderRepository depositOrderRepository;
    private final DepositEventRepository depositEventRepository;

    @PersistenceContext(unitName = "core")
    private EntityManager coreEm;

    public DepositVipPointService(DepositOrderRepository depositOrderRepository,
                                  DepositEventRepository depositEventRepository) {
        this.depositOrderRepository = depositOrderRepository;
        this.depositEventRepository = depositEventRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void grantForSuccessfulOrder(String orderCode) {
        if (orderCode == null || orderCode.isBlank()) return;
        DepositOrderEntity order = depositOrderRepository.findDetailedByOrderCodeForUpdate(orderCode.trim())
                .orElse(null);
        if (order == null || order.getId() == null || order.getUser() == null
                || !"SUCCESS".equalsIgnoreCase(order.getStatus())) return;
        if (depositEventRepository.existsByDepositOrder_IdAndEventType(order.getId(), EVENT_TYPE)) return;

        Long packageChip = order.getDepositPackage() == null ? null : order.getDepositPackage().getChipAmount();
        long points = DepositChipCalculator.resolveBaseChip(order.getAmount(), packageChip);
        if (points <= 0L) return;

        long userId = order.getUser().getId();
        Long currentPoints = numberOrNull(coreEm.createNativeQuery(
                "SELECT vip_points FROM promo.user_vip WITH (UPDLOCK, HOLDLOCK) WHERE user_id = ?")
                .setParameter(1, userId).getResultList());
        long newPoints = safeAdd(currentPoints == null ? 0L : currentPoints, points);
        Long tierId = resolveTierId(newPoints);
        if (tierId == null) {
            throw new IllegalStateException("Chưa cấu hình promo.vip_tiers để cộng điểm VIP.");
        }

        if (currentPoints == null) {
            coreEm.createNativeQuery("""
                    INSERT INTO promo.user_vip(user_id, vip_tier_id, vip_points, updated_at)
                    VALUES (?, ?, ?, SYSUTCDATETIME())
                    """)
                    .setParameter(1, userId).setParameter(2, tierId)
                    .setParameter(3, newPoints).executeUpdate();
        } else {
            coreEm.createNativeQuery("""
                    UPDATE promo.user_vip
                       SET vip_points = ?, vip_tier_id = ?, updated_at = SYSUTCDATETIME()
                     WHERE user_id = ?
                    """)
                    .setParameter(1, newPoints).setParameter(2, tierId)
                    .setParameter(3, userId).executeUpdate();
        }

        DepositEventEntity marker = new DepositEventEntity();
        marker.setDepositOrder(order);
        marker.setEventType(EVENT_TYPE);
        marker.setRawPayload("baseChip=" + points + "&vipPointsAfter=" + newPoints + "&vipTierId=" + tierId);
        marker.setSignatureOk(Boolean.TRUE);
        marker.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
        depositEventRepository.save(marker);
    }

    private Long resolveTierId(long points) {
        // Giao diện người chơi dùng hệ VIP0..VIP10. Database cũ còn có các tier
        // BRONZE/SILVER/GOLD song song, vì vậy phải ưu tiên code VIP để tránh
        // cộng điểm xong lại gán nhầm người chơi sang tier legacy.
        List<?> vipRows = coreEm.createNativeQuery("""
                SELECT TOP 1 id
                  FROM promo.vip_tiers
                 WHERE UPPER(code) LIKE N'VIP%' AND min_points <= ?
                 ORDER BY min_points DESC, id DESC
                """).setParameter(1, points).getResultList();
        if (!vipRows.isEmpty()) return ((Number) vipRows.get(0)).longValue();

        List<?> rows = coreEm.createNativeQuery("""
                SELECT TOP 1 id
                  FROM promo.vip_tiers
                 WHERE min_points <= ?
                 ORDER BY min_points DESC, id DESC
                """).setParameter(1, points).getResultList();
        if (!rows.isEmpty()) return ((Number) rows.get(0)).longValue();

        List<?> lowest = coreEm.createNativeQuery(
                "SELECT TOP 1 id FROM promo.vip_tiers ORDER BY min_points ASC, id ASC").getResultList();
        return lowest.isEmpty() ? null : ((Number) lowest.get(0)).longValue();
    }

    private Long numberOrNull(List<?> rows) {
        return rows == null || rows.isEmpty() || rows.get(0) == null
                ? null : ((Number) rows.get(0)).longValue();
    }

    private long safeAdd(long a, long b) {
        if (b > 0L && a > Long.MAX_VALUE - b) throw new IllegalStateException("Điểm VIP vượt giới hạn.");
        return a + b;
    }
}
