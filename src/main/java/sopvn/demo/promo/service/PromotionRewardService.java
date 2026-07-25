package sopvn.demo.promo.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.payment.entity.DepositOrderEntity;
import sopvn.demo.payment.service.DepositChipCalculator;
import sopvn.demo.promo.entity.PromotionClaimEntity;
import sopvn.demo.promo.entity.PromotionEntity;
import sopvn.demo.promo.entity.PromotionRuleEntity;
import sopvn.demo.promo.repository.PromotionClaimRepository;
import sopvn.demo.promo.repository.PromotionRepository;
import sopvn.demo.promo.repository.PromotionRuleRepository;
import sopvn.demo.wallet.entity.WalletEntity;
import sopvn.demo.wallet.entity.WalletLedgerEntryEntity;
import sopvn.demo.wallet.repository.WalletLedgerEntryRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
public class PromotionRewardService {

    private final PromotionRepository promotionRepository;
    private final PromotionRuleRepository promotionRuleRepository;
    private final PromotionClaimRepository promotionClaimRepository;
    private final WalletLedgerEntryRepository walletLedgerEntryRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @PersistenceContext
    private EntityManager entityManager;

    public PromotionRewardService(PromotionRepository promotionRepository,
                                  PromotionRuleRepository promotionRuleRepository,
                                  PromotionClaimRepository promotionClaimRepository,
                                  WalletLedgerEntryRepository walletLedgerEntryRepository) {
        this.promotionRepository = promotionRepository;
        this.promotionRuleRepository = promotionRuleRepository;
        this.promotionClaimRepository = promotionClaimRepository;
        this.walletLedgerEntryRepository = walletLedgerEntryRepository;
    }

    /**
     * Lightweight account check used when rendering the deposit page.
     * Amount rules are checked live in JavaScript and checked again on the server
     * before a VNPAY order is created.
     */
    @Transactional(readOnly = true)
    public PromotionAvailability getPromotionAvailability(Long userId, Long promotionId) {
        if (userId == null || promotionId == null) {
            return new PromotionAvailability(false, "Không xác định được tài khoản hoặc khuyến mãi.");
        }

        PromotionEntity promotion = promotionRepository.findActiveById(promotionId).orElse(null);
        if (promotion == null) {
            return new PromotionAvailability(false, "Khuyến mãi đã hết hạn hoặc đang tắt.");
        }

        PromotionRuleEntity rule = firstRule(promotionId);
        if (rule == null) {
            return new PromotionAvailability(false, "Khuyến mãi chưa được cấu hình điều kiện.");
        }

        String accountError = accountEligibilityError(userId, promotion, rule, LocalDateTime.now(), null);
        if (accountError != null) {
            return new PromotionAvailability(false, accountError);
        }

        return new PromotionAvailability(true, "Có thể chọn khi số tiền nạp đạt điều kiện.");
    }

    @Transactional(readOnly = true)
    public void validateSelectedDepositPromotion(Long userId, Long promotionId, long amountVnd) {
        if (promotionId == null) {
            return;
        }
        if (userId == null) {
            throw new IllegalArgumentException("Không xác định được tài khoản nhận khuyến mãi.");
        }

        PromotionEntity promotion = promotionRepository.findActiveById(promotionId)
                .orElseThrow(() -> new IllegalArgumentException("Khuyến mãi đã hết hạn hoặc đang tắt."));
        PromotionRuleEntity rule = firstRule(promotionId);
        if (rule == null) {
            throw new IllegalArgumentException("Khuyến mãi chưa được cấu hình điều kiện áp dụng.");
        }

        long minAmount = readLong(rule.getParamsJson(), "minAmount",
                readLong(rule.getParamsJson(), "minDeposit", 0L));
        if (amountVnd < minAmount) {
            throw new IllegalArgumentException("Khuyến mãi \"" + promotion.getName()
                    + "\" yêu cầu nạp tối thiểu " + formatMoney(minAmount) + ".");
        }

        long fixedBonus = readLong(rule.getParamsJson(), "bonusChip", 0L);
        long percentBonus = readLong(rule.getParamsJson(), "bonusPercent", 0L);
        if (fixedBonus <= 0L && percentBonus <= 0L) {
            throw new IllegalArgumentException("Khuyến mãi chưa cấu hình mức thưởng hợp lệ.");
        }

        String accountError = accountEligibilityError(userId, promotion, rule, LocalDateTime.now(), null);
        if (accountError != null) {
            throw new IllegalArgumentException(accountError);
        }
    }

    @Transactional
    public long applySelectedDepositPromotion(DepositOrderEntity order, WalletEntity wallet, Long promotionId) {
        if (order == null || wallet == null || promotionId == null) {
            return 0L;
        }
        PromotionEntity promotion = promotionRepository.findActiveById(promotionId).orElse(null);
        if (promotion == null) {
            return 0L;
        }

        long totalGranted = 0L;
        List<PromotionRuleEntity> rules = promotionRuleRepository.findByPromotion_IdOrderByIdAsc(promotion.getId());
        for (PromotionRuleEntity rule : rules) {
            totalGranted = safeAdd(totalGranted, applySingleRule(promotion, rule, order, wallet),
                    "Tổng CHIP khuyến mãi vượt giới hạn hệ thống.");
        }
        return totalGranted;
    }

    /**
     * Kept for admin/legacy flows. The client deposit page deliberately does not
     * call this method when the user selected "Không dùng khuyến mãi".
     */
    @Transactional
    public long applyDepositPromotions(DepositOrderEntity order, WalletEntity wallet) {
        if (order == null || wallet == null) {
            return 0L;
        }

        long totalGranted = 0L;
        List<PromotionEntity> promotions = promotionRepository.findActiveNow();
        for (PromotionEntity promotion : promotions) {
            List<PromotionRuleEntity> rules = promotionRuleRepository.findByPromotion_IdOrderByIdAsc(promotion.getId());
            for (PromotionRuleEntity rule : rules) {
                totalGranted += applySingleRule(promotion, rule, order, wallet);
            }
        }
        return totalGranted;
    }

    private long applySingleRule(PromotionEntity promotion,
                                 PromotionRuleEntity rule,
                                 DepositOrderEntity order,
                                 WalletEntity wallet) {
        Long userId = order.getUser() == null ? null : order.getUser().getId();
        if (userId == null || order.getId() == null) {
            return 0L;
        }

        if (promotionClaimRepository.existsByPromotion_IdAndUser_IdAndRefTypeAndRefId(
                promotion.getId(), userId, "DEPOSIT_ORDER", order.getId())) {
            return 0L;
        }

        long amount = order.getAmount() == null ? 0L : order.getAmount().longValue();
        long minAmount = readLong(rule.getParamsJson(), "minAmount",
                readLong(rule.getParamsJson(), "minDeposit", 0L));
        if (amount < minAmount) {
            return 0L;
        }

        String accountError = accountEligibilityError(
                userId,
                promotion,
                rule,
                order.getCompletedAt() != null ? order.getCompletedAt() : LocalDateTime.now(),
                order.getId()
        );
        if (accountError != null) {
            return 0L;
        }

        long bonusChip = calculateBonusChip(rule, order);
        if (bonusChip <= 0L) {
            return 0L;
        }

        String idempotencyKey = "PROMO_DEP_" + promotion.getCode() + "_" + order.getId();
        if (walletLedgerEntryRepository.existsByIdempotencyKey(idempotencyKey)) {
            return 0L;
        }

        long balanceBefore = nvl(wallet.getAvailableBalance());
        long balanceAfter = safeAdd(balanceBefore, bonusChip,
                "Số dư ví vượt giới hạn khi cộng CHIP khuyến mãi.");
        wallet.setAvailableBalance(balanceAfter);
        wallet.setLifetimeEarned(safeAdd(
                nvl(wallet.getLifetimeEarned()), bonusChip,
                "Tổng CHIP tích lũy vượt giới hạn khi cộng khuyến mãi."));

        WalletLedgerEntryEntity ledger = new WalletLedgerEntryEntity();
        ledger.setWallet(wallet);
        ledger.setType("BONUS");
        ledger.setDirection("CREDIT");
        ledger.setAmount(bonusChip);
        ledger.setRefType("PROMOTION");
        ledger.setRefId(promotion.getId());
        ledger.setIdempotencyKey(idempotencyKey);
        ledger.setBalanceBefore(balanceBefore);
        ledger.setBalanceAfter(balanceAfter);
        ledger.setCreatedAt(LocalDateTime.now());
        walletLedgerEntryRepository.save(ledger);

        long wagerMultiplier = Math.max(0L, readLong(rule.getParamsJson(), "wagerMultiplier", 0L));
        // Wagering is based on the promotional chip, not the original deposit.
        long requiredWager = safeMultiply(
                bonusChip, wagerMultiplier,
                "Điều kiện cược của khuyến mãi vượt giới hạn hệ thống.");
        int expiryDays = (int) Math.max(0L, readLong(rule.getParamsJson(), "expiryDays", 0L));
        LocalDateTime claimAt = LocalDateTime.now();

        PromotionClaimEntity claim = new PromotionClaimEntity();
        claim.setPromotion(promotion);
        claim.setUser(order.getUser());
        claim.setClaimAt(claimAt);
        claim.setGrantedChip(bonusChip);
        claim.setRefType("DEPOSIT_ORDER");
        claim.setRefId(order.getId());
        claim.setRequiredWager(requiredWager);
        claim.setCurrentWager(0L);
        claim.setWageringStatus(requiredWager > 0L ? "LOCKED" : "COMPLETED");
        claim.setExpiresAt(expiryDays > 0 ? claimAt.plusDays(expiryDays) : null);
        promotionClaimRepository.save(claim);

        return bonusChip;
    }

    private String accountEligibilityError(Long userId,
                                           PromotionEntity promotion,
                                           PromotionRuleEntity rule,
                                           LocalDateTime referenceTime,
                                           Long currentOrderId) {
        long alreadyClaimed = promotionClaimRepository.countByPromotion_IdAndUser_Id(promotion.getId(), userId);
        int maxClaims = rule.getMaxClaimsPerUser() == null ? 1 : rule.getMaxClaimsPerUser();
        if (maxClaims > 0 && alreadyClaimed >= maxClaims) {
            return "Bạn đã nhận khuyến mãi \"" + promotion.getName() + "\" đủ " + maxClaims + " lần.";
        }

        String ruleType = rule.getRuleType() == null
                ? ""
                : rule.getRuleType().trim().toUpperCase(Locale.ROOT);
        LocalDateTime time = referenceTime != null ? referenceTime : LocalDateTime.now();
        long excludeOrderId = currentOrderId == null ? -1L : currentOrderId;
        long successfulBefore = countSuccessfulDeposits(userId, excludeOrderId);

        return switch (ruleType) {
            case "FIRST_DEPOSIT" -> successfulBefore == 0L
                    ? null
                    : "Khuyến mãi này chỉ dành cho lần nạp đầu tiên của tài khoản.";
            case "DAILY_FIRST_DEPOSIT" -> countSuccessfulDepositsOnDate(userId, time, excludeOrderId) == 0L
                    ? null
                    : "Hôm nay bạn đã có một đơn nạp thành công nên không thể nhận ưu đãi này.";
            case "RELOAD_DEPOSIT" -> successfulBefore > 0L
                    ? null
                    : "Khuyến mãi nạp lại chỉ áp dụng sau khi tài khoản đã từng nạp thành công.";
            case "DAILY_RELOAD_DEPOSIT" -> {
                if (successfulBefore <= 0L) {
                    yield "Khuyến mãi nạp lại chỉ áp dụng sau khi tài khoản đã từng nạp thành công.";
                }
                yield countSuccessfulDepositsOnDate(userId, time, excludeOrderId) == 0L
                        ? null
                        : "Hôm nay bạn đã dùng đơn nạp lại đầu tiên.";
            }
            case "WEEKEND_DEPOSIT" -> isWeekend(time)
                    ? null
                    : "Khuyến mãi này chỉ áp dụng vào thứ Bảy và Chủ nhật.";
            case "DEPOSIT_AMOUNT" -> null;
            default -> "Loại điều kiện khuyến mãi chưa được hệ thống hỗ trợ.";
        };
    }

    /**
     * Tính trước CHIP khuyến mãi của một đơn nạp mà không tạo claim và không cộng ví.
     * Dùng chung cho phần tóm tắt Web/Mobile để số hiển thị khớp tuyệt đối với
     * công thức sẽ áp dụng sau khi VNPAY xác nhận thành công.
     */
    @Transactional(readOnly = true)
    public long previewSelectedDepositPromotionBonus(DepositOrderEntity order) {
        if (order == null || order.getSelectedPromotion() == null
                || order.getSelectedPromotion().getId() == null) {
            return 0L;
        }
        PromotionRuleEntity rule = firstRule(order.getSelectedPromotion().getId());
        return rule == null ? 0L : calculateBonusChip(rule, order);
    }

    private long calculateBonusChip(PromotionRuleEntity rule, DepositOrderEntity order) {
        long fixedBonus = Math.max(0L, readLong(rule.getParamsJson(), "bonusChip", 0L));
        if (fixedBonus > 0L) {
            return fixedBonus;
        }

        long percent = Math.max(0L, readLong(rule.getParamsJson(), "bonusPercent", 0L));
        if (percent <= 0L) {
            return 0L;
        }

        long baseChip = calculateBaseDepositChip(order);
        long calculated = safeMultiply(
                baseChip, percent,
                "Mức phần trăm khuyến mãi vượt giới hạn hệ thống.") / 100L;
        long maxBonus = Math.max(0L, readLong(rule.getParamsJson(), "maxBonusChip", 0L));
        return maxBonus > 0L ? Math.min(calculated, maxBonus) : calculated;
    }

    private PromotionRuleEntity firstRule(Long promotionId) {
        List<PromotionRuleEntity> rules = promotionRuleRepository.findByPromotion_IdOrderByIdAsc(promotionId);
        return rules == null || rules.isEmpty() ? null : rules.get(0);
    }

    private long countSuccessfulDeposits(Long userId, Long currentOrderId) {
        Object value = entityManager.createNativeQuery("""
                SELECT COUNT(1)
                FROM payment.deposit_orders
                WHERE user_id = ?
                  AND status = N'SUCCESS'
                  AND id <> ?
                """)
                .setParameter(1, userId)
                .setParameter(2, currentOrderId)
                .getSingleResult();
        return value == null ? 0L : ((Number) value).longValue();
    }

    private long countSuccessfulDepositsOnDate(Long userId, LocalDateTime completedAt, Long currentOrderId) {
        LocalDateTime dt = completedAt != null ? completedAt : LocalDateTime.now();
        LocalDateTime startOfDay = dt.toLocalDate().atStartOfDay();
        LocalDateTime endOfDay = dt.toLocalDate().plusDays(1).atStartOfDay();
        Object value = entityManager.createNativeQuery("""
                SELECT COUNT(1)
                FROM payment.deposit_orders
                WHERE user_id = ?
                  AND status = N'SUCCESS'
                  AND id <> ?
                  AND completed_at >= ?
                  AND completed_at < ?
                """)
                .setParameter(1, userId)
                .setParameter(2, currentOrderId)
                .setParameter(3, startOfDay)
                .setParameter(4, endOfDay)
                .getSingleResult();
        return value == null ? 0L : ((Number) value).longValue();
    }

    private boolean isWeekend(LocalDateTime completedAt) {
        DayOfWeek dayOfWeek = (completedAt != null ? completedAt : LocalDateTime.now()).getDayOfWeek();
        return dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY;
    }

    private long calculateBaseDepositChip(DepositOrderEntity order) {
        if (order == null) {
            return 0L;
        }
        return DepositChipCalculator.resolveBaseChip(
                order.getAmount(),
                order.getDepositPackage() == null
                        ? null
                        : order.getDepositPackage().getChipAmount());
    }

    private long readLong(String json, String field, long fallback) {
        if (json == null || json.isBlank()) {
            return fallback;
        }
        try {
            JsonNode root = objectMapper.readTree(json);
            if (!root.has(field) || root.get(field).isNull()) {
                return fallback;
            }
            return root.get(field).asLong(fallback);
        } catch (Exception ex) {
            return fallback;
        }
    }

    private String formatMoney(long amount) {
        return String.format(Locale.US, "%,d", amount).replace(',', '.') + "đ";
    }

    private long safeAdd(long left, long right, String message) {
        try {
            return Math.addExact(left, right);
        } catch (ArithmeticException ex) {
            throw new IllegalStateException(message, ex);
        }
    }

    private long safeMultiply(long left, long right, String message) {
        try {
            return Math.multiplyExact(left, right);
        } catch (ArithmeticException ex) {
            throw new IllegalStateException(message, ex);
        }
    }

    private long nvl(Long value) {
        return value == null ? 0L : value;
    }

    public record PromotionAvailability(boolean eligible, String message) {
    }
}
