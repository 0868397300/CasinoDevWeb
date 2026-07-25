package sopvn.demo.payment.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.promo.entity.PromotionClaimEntity;
import sopvn.demo.promo.repository.PromotionClaimRepository;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Bộ máy doanh số cược dùng chung cho tiền nạp, khuyến mãi nạp và hoàn trả.
 *
 * Quy tắc quan trọng:
 * 1. Chỉ cược SETTLED mới được tính.
 * 2. Cược trước thời điểm phát sinh nghĩa vụ không được tính.
 * 3. Mỗi CHIP cược chỉ được phân bổ một lần, không thể đồng thời mở khóa tiền nạp
 *    và nhiều khoản khuyến mãi.
 * 4. Khoản hoàn trả của game nào chỉ nhận cược từ đúng game đó.
 * 5. Khuyến mãi nạp/tiền nạp cho phép cược ở mọi game.
 */
@Service
public class WagerRequirementService {

    public static final String REF_CASHBACK_GAME = "CASHBACK_GAME";

    @PersistenceContext(unitName = "core")
    private EntityManager coreEm;

    @PersistenceContext(unitName = "history")
    private EntityManager historyEm;

    private final PromotionClaimRepository promotionClaimRepository;

    /** Chỉ yêu cầu cược một phần tiền nạp vì 1 CHIP = 1.000đ. */
    @Value("${app.withdraw.deposit-wager-percent:10}")
    private long depositWagerPercent;

    /** Khuyến mãi gắn với đơn nạp chỉ cần cược một phần bonus ở mọi game. */
    @Value("${app.withdraw.deposit-promotion-wager-percent:10}")
    private long depositPromotionWagerPercent;

    /** Khoản hoàn trả chỉ cần cược lại một phần tại đúng game đã nhận. */
    @Value("${app.withdraw.cashback-wager-percent:10}")
    private long cashbackWagerPercent;

    /**
     * Core DB đang lưu thời gian nghiệp vụ bằng giờ Việt Nam, trong khi History DB
     * dùng SYSUTCDATETIME(). Chuẩn hóa về UTC trước khi so sánh để cược SETTLED
     * vừa phát sinh được ghi nhận ngay, không phải chờ lệch 7 giờ.
     */
    @Value("${app.business-time-zone:Asia/Ho_Chi_Minh}")
    private String businessTimeZone;

    public WagerRequirementService(PromotionClaimRepository promotionClaimRepository) {
        this.promotionClaimRepository = promotionClaimRepository;
    }

    @Transactional
    public WagerSummary refreshAndSummarize(long userId) {
        List<Obligation> obligations = new ArrayList<>();
        obligations.addAll(loadDepositObligations(userId));

        List<PromotionClaimEntity> claims = promotionClaimRepository.findProgressByUserId(userId);
        Map<Long, PromotionClaimEntity> claimById = new HashMap<>();
        if (claims != null) {
            for (PromotionClaimEntity claim : claims) {
                String claimRefType = safe(claim.getRefType());
                boolean cashback = REF_CASHBACK_GAME.equalsIgnoreCase(claimRefType);
                boolean depositPromotion = "DEPOSIT_ORDER".equalsIgnoreCase(claimRefType);
                long storedRequired = nvl(claim.getRequiredWager());
                long grantedChip = nvl(claim.getGrantedChip());
                long required = cashback
                        ? percentageOf(grantedChip, cashbackWagerPercent)
                        : (depositPromotion && storedRequired > 0L && grantedChip > 0L
                            ? Math.min(storedRequired, percentageOf(grantedChip, depositPromotionWagerPercent))
                            : storedRequired);

                // Tự giảm nghĩa vụ cũ khi đổi cấu hình. Không thêm bảng/cột; chỉ cập nhật
                // required_wager/current_wager/status của claim hiện có.
                if ((cashback || depositPromotion) && storedRequired != required) {
                    claim.setRequiredWager(required);
                    long current = Math.min(nvl(claim.getCurrentWager()), required);
                    claim.setCurrentWager(current);
                    claim.setWageringStatus(current >= required ? "COMPLETED" : "LOCKED");
                }

                if (required <= 0L) {
                    if (!"COMPLETED".equalsIgnoreCase(claim.getWageringStatus())) {
                        claim.setCurrentWager(0L);
                        claim.setWageringStatus("COMPLETED");
                    }
                    continue;
                }

                Long gameId = cashback ? claim.getRefId() : null;
                ObligationType type = cashback ? ObligationType.CASHBACK : ObligationType.PROMOTION;
                obligations.add(new Obligation(
                        type,
                        claim.getClaimAt() == null
                                ? LocalDateTime.of(2000, 1, 1, 0, 0)
                                : businessLocalToUtc(claim.getClaimAt()),
                        required,
                        claim.getId() == null ? Long.MAX_VALUE : claim.getId(),
                        claim.getId(),
                        gameId,
                        cashback ? resolveGameName(gameId) : null
                ));
                if (claim.getId() != null) {
                    claimById.put(claim.getId(), claim);
                }
            }
        }

        if (obligations.isEmpty()) {
            if (claims != null && !claims.isEmpty()) {
                promotionClaimRepository.saveAll(claims);
            }
            return WagerSummary.none();
        }

        obligations.sort(Comparator
                .comparing(Obligation::startedAt)
                .thenComparing(o -> o.type() == ObligationType.DEPOSIT ? 0 : 1)
                .thenComparingLong(Obligation::sequence));

        LocalDateTime fromAt = obligations.get(0).startedAt();
        BetLoadResult betLoad = loadSettledBets(userId, fromAt);

        if (betLoad.available()) {
            for (BetEvent bet : betLoad.bets()) {
                long remainingStake = bet.amount();
                if (remainingStake <= 0L) {
                    continue;
                }

                // Ưu tiên nghĩa vụ bị giới hạn game để cược đúng game không bị nghĩa vụ
                // "mọi game" lấy mất trước. Phần còn lại mới phân bổ cho tiền nạp/promo nạp.
                remainingStake = allocate(remainingStake, bet, obligations, true);
                if (remainingStake > 0L) {
                    allocate(remainingStake, bet, obligations, false);
                }
            }

            if (claims != null) {
                for (Obligation obligation : obligations) {
                    if (obligation.claimId() == null) {
                        continue;
                    }
                    PromotionClaimEntity claim = claimById.get(obligation.claimId());
                    if (claim == null) {
                        continue;
                    }
                    long current = Math.min(obligation.allocated(), obligation.required());
                    claim.setCurrentWager(current);
                    claim.setWageringStatus(current >= obligation.required() ? "COMPLETED" : "LOCKED");
                }
                promotionClaimRepository.saveAll(claims);
            }
        } else {
            // History DB lỗi: không đoán rằng người chơi đã đủ cược. Giữ tiến độ claim
            // đã lưu gần nhất, còn nghĩa vụ tiền nạp vẫn khóa an toàn.
            for (Obligation obligation : obligations) {
                if (obligation.claimId() == null) {
                    continue;
                }
                PromotionClaimEntity claim = claimById.get(obligation.claimId());
                if (claim != null) {
                    obligation.setAllocated(Math.min(nvl(claim.getCurrentWager()), obligation.required()));
                }
            }
        }

        long depositRequired = 0L;
        long depositCurrent = 0L;
        long promoRequired = 0L;
        long promoCurrent = 0L;
        long cashbackRequired = 0L;
        long cashbackCurrent = 0L;
        List<GameWagerDetail> cashbackDetails = new ArrayList<>();

        for (Obligation obligation : obligations) {
            long current = Math.min(obligation.allocated(), obligation.required());
            long remaining = Math.max(0L, obligation.required() - current);
            if (remaining <= 0L) {
                continue;
            }

            switch (obligation.type()) {
                case DEPOSIT -> {
                    depositRequired = safeAdd(depositRequired, obligation.required());
                    depositCurrent = safeAdd(depositCurrent, current);
                }
                case PROMOTION -> {
                    promoRequired = safeAdd(promoRequired, obligation.required());
                    promoCurrent = safeAdd(promoCurrent, current);
                }
                case CASHBACK -> {
                    cashbackRequired = safeAdd(cashbackRequired, obligation.required());
                    cashbackCurrent = safeAdd(cashbackCurrent, current);
                    cashbackDetails.add(new GameWagerDetail(
                            obligation.claimId(),
                            obligation.gameId(),
                            safeName(obligation.gameName(), obligation.gameId()),
                            obligation.required(),
                            current,
                            remaining
                    ));
                }
            }
        }

        long totalRequired = safeAdd(safeAdd(depositRequired, promoRequired), cashbackRequired);
        long totalCurrent = safeAdd(safeAdd(depositCurrent, promoCurrent), cashbackCurrent);
        long totalRemaining = Math.max(0L, totalRequired - totalCurrent);

        return new WagerSummary(
                new WagerBucket(depositRequired, depositCurrent, Math.max(0L, depositRequired - depositCurrent)),
                new WagerBucket(promoRequired, promoCurrent, Math.max(0L, promoRequired - promoCurrent)),
                new WagerBucket(cashbackRequired, cashbackCurrent, Math.max(0L, cashbackRequired - cashbackCurrent)),
                totalRequired,
                totalCurrent,
                totalRemaining,
                totalRemaining <= 0L && betLoad.available(),
                betLoad.available(),
                cashbackDetails
        );
    }

    private long allocate(long available,
                          BetEvent bet,
                          List<Obligation> obligations,
                          boolean restrictedOnly) {
        long remainingStake = available;
        for (Obligation obligation : obligations) {
            if (remainingStake <= 0L) {
                break;
            }
            if (obligation.startedAt().isAfter(bet.placedAt())) {
                continue;
            }

            boolean restricted = obligation.type() == ObligationType.CASHBACK;
            if (restrictedOnly != restricted) {
                continue;
            }
            if (restricted && (obligation.gameId() == null || !obligation.gameId().equals(bet.gameId()))) {
                continue;
            }

            long need = Math.max(0L, obligation.required() - obligation.allocated());
            if (need <= 0L) {
                continue;
            }
            long used = Math.min(need, remainingStake);
            obligation.setAllocated(safeAdd(obligation.allocated(), used));
            remainingStake -= used;
        }
        return remainingStake;
    }

    @SuppressWarnings("unchecked")
    private List<Obligation> loadDepositObligations(long userId) {
        List<Object[]> rows = coreEm.createNativeQuery("""
                SELECT d.id,
                       COALESCE(d.completed_at, d.created_at) AS occurred_at,
                       COALESCE(
                           (
                               SELECT TOP 1 le.amount
                               FROM wallet.wallet_ledger_entries le
                               WHERE le.ref_type = N'DEPOSIT_ORDER'
                                 AND le.ref_id = d.id
                                 AND le.type = N'DEPOSIT'
                                 AND le.direction = N'CREDIT'
                               ORDER BY le.id ASC
                           ),
                           CASE
                               WHEN p.id IS NOT NULL
                                   THEN ISNULL(p.chip_amount, 0) + ISNULL(p.bonus_chip, 0)
                               ELSE CONVERT(BIGINT, FLOOR(d.amount / 1000))
                           END
                       ) AS required_chip
                FROM payment.deposit_orders d
                LEFT JOIN payment.deposit_packages p ON p.id = d.package_id
                WHERE d.user_id = ?
                  AND d.status = N'SUCCESS'
                ORDER BY COALESCE(d.completed_at, d.created_at), d.id
                """)
                .setParameter(1, userId)
                .getResultList();

        List<Obligation> result = new ArrayList<>(rows.size());
        for (Object[] row : rows) {
            LocalDateTime localAt = toLocalDateTime(row[1]);
            LocalDateTime at = businessLocalToUtc(localAt);
            long creditedChip = toLong(row[2]);
            long amount = percentageOf(creditedChip, depositWagerPercent);
            if (at != null && amount > 0L) {
                result.add(new Obligation(
                        ObligationType.DEPOSIT,
                        at,
                        amount,
                        toLong(row[0]),
                        null,
                        null,
                        null
                ));
            }
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private BetLoadResult loadSettledBets(long userId, LocalDateTime fromAt) {
        try {
            List<Object[]> rows = historyEm.createNativeQuery("""
                    SELECT b.id,
                           b.placed_at,
                           b.total_stake,
                           r.game_id
                    FROM game.bets b
                    JOIN game.game_rounds r ON r.id = b.round_id
                    WHERE b.user_id = ?
                      AND b.placed_at >= ?
                      AND b.status = N'SETTLED'
                      AND b.total_stake > 0
                    ORDER BY b.placed_at, b.id
                    """)
                    .setParameter(1, userId)
                    .setParameter(2, Timestamp.valueOf(fromAt))
                    .getResultList();

            List<BetEvent> bets = new ArrayList<>(rows.size());
            for (Object[] row : rows) {
                LocalDateTime at = toLocalDateTime(row[1]);
                long amount = toLong(row[2]);
                Long gameId = row[3] instanceof Number n ? n.longValue() : null;
                if (at != null && amount > 0L && gameId != null) {
                    bets.add(new BetEvent(toLong(row[0]), at, amount, gameId));
                }
            }
            return new BetLoadResult(true, bets);
        } catch (Exception ex) {
            return new BetLoadResult(false, List.of());
        }
    }

    private String resolveGameName(Long gameId) {
        if (gameId == null) {
            return "Game không xác định";
        }
        try {
            Object value = coreEm.createNativeQuery("SELECT TOP 1 name FROM game.games WHERE id = ?")
                    .setParameter(1, gameId)
                    .getSingleResult();
            return value == null ? "Game #" + gameId : String.valueOf(value);
        } catch (Exception ex) {
            return "Game #" + gameId;
        }
    }

    private String safeName(String name, Long gameId) {
        return name == null || name.isBlank() ? "Game #" + (gameId == null ? "?" : gameId) : name;
    }

    private String safe(String value) {
        return value == null ? "" : value.trim();
    }

    private long nvl(Long value) {
        return value == null ? 0L : Math.max(0L, value);
    }

    private long toLong(Object value) {
        return value instanceof Number number ? number.longValue() : 0L;
    }

    private LocalDateTime toLocalDateTime(Object value) {
        if (value instanceof LocalDateTime localDateTime) {
            return localDateTime;
        }
        if (value instanceof Timestamp timestamp) {
            return timestamp.toLocalDateTime();
        }
        return null;
    }



    private LocalDateTime businessLocalToUtc(LocalDateTime value) {
        if (value == null) {
            return null;
        }
        try {
            ZoneId zone = ZoneId.of(businessTimeZone == null || businessTimeZone.isBlank()
                    ? "Asia/Ho_Chi_Minh"
                    : businessTimeZone.trim());
            return value.atZone(zone)
                    .withZoneSameInstant(ZoneOffset.UTC)
                    .toLocalDateTime();
        } catch (Exception ignored) {
            // Fail-safe cho cấu hình timezone sai: hệ thống hiện vận hành theo UTC+7.
            return value.minusHours(7);
        }
    }

    private long percentageOf(long amount, long percent) {
        if (amount <= 0L || percent <= 0L) {
            return 0L;
        }
        long safePercent = Math.min(100L, percent);
        if (amount > Long.MAX_VALUE / safePercent) {
            return Long.MAX_VALUE / 100L;
        }
        // Dùng floor để 4.500 CHIP ở mức 10% còn đúng 450 CHIP.
        return Math.max(1L, (amount * safePercent) / 100L);
    }

    private long safeAdd(long left, long right) {
        if (right > 0L && left > Long.MAX_VALUE - right) {
            return Long.MAX_VALUE;
        }
        return left + right;
    }

    private enum ObligationType {
        DEPOSIT,
        PROMOTION,
        CASHBACK
    }

    private static final class Obligation {
        private final ObligationType type;
        private final LocalDateTime startedAt;
        private final long required;
        private final long sequence;
        private final Long claimId;
        private final Long gameId;
        private final String gameName;
        private long allocated;

        private Obligation(ObligationType type,
                           LocalDateTime startedAt,
                           long required,
                           long sequence,
                           Long claimId,
                           Long gameId,
                           String gameName) {
            this.type = type;
            this.startedAt = startedAt;
            this.required = required;
            this.sequence = sequence;
            this.claimId = claimId;
            this.gameId = gameId;
            this.gameName = gameName;
        }

        ObligationType type() { return type; }
        LocalDateTime startedAt() { return startedAt; }
        long required() { return required; }
        long sequence() { return sequence; }
        Long claimId() { return claimId; }
        Long gameId() { return gameId; }
        String gameName() { return gameName; }
        long allocated() { return allocated; }
        void setAllocated(long allocated) { this.allocated = Math.max(0L, allocated); }
    }

    private record BetEvent(long id, LocalDateTime placedAt, long amount, Long gameId) {
    }

    private record BetLoadResult(boolean available, List<BetEvent> bets) {
    }

    public record WagerBucket(long required, long current, long remaining) {
        public static WagerBucket none() { return new WagerBucket(0L, 0L, 0L); }
    }

    public record GameWagerDetail(Long claimId,
                                  Long gameId,
                                  String gameName,
                                  long required,
                                  long current,
                                  long remaining) {
    }

    public record WagerSummary(WagerBucket deposit,
                               WagerBucket promotion,
                               WagerBucket cashback,
                               long totalRequired,
                               long totalCurrent,
                               long totalRemaining,
                               boolean completed,
                               boolean historyAvailable,
                               List<GameWagerDetail> cashbackDetails) {
        public static WagerSummary none() {
            return new WagerSummary(
                    WagerBucket.none(), WagerBucket.none(), WagerBucket.none(),
                    0L, 0L, 0L, true, true, List.of()
            );
        }
    }
}
