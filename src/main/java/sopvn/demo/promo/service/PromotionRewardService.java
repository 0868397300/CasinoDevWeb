package sopvn.demo.promo.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.payment.entity.DepositOrderEntity;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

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
            totalGranted += applySingleRule(promotion, rule, order, wallet);
        }
        return totalGranted;
    }

    @Transactional
    public long applyDepositPromotions(DepositOrderEntity order, WalletEntity wallet) {
        if (order == null || wallet == null || order.getUser() == null || order.getId() == null) {
            return 0L;
        }
        if (!"SUCCESS".equalsIgnoreCase(order.getStatus())) {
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
        Long userId = order.getUser().getId();
        if (userId == null) {
            return 0L;
        }

        if (promotionClaimRepository.existsByPromotion_IdAndUser_IdAndRefTypeAndRefId(
                promotion.getId(), userId, "DEPOSIT_ORDER", order.getId())) {
            return 0L;
        }

        long alreadyClaimed = promotionClaimRepository.countByPromotion_IdAndUser_Id(promotion.getId(), userId);
        int maxClaims = rule.getMaxClaimsPerUser() == null ? 1 : rule.getMaxClaimsPerUser();
        if (maxClaims > 0 && alreadyClaimed >= maxClaims) {
            return 0L;
        }

        long minAmount = readLong(rule.getParamsJson(), "minAmount",
                readLong(rule.getParamsJson(), "minDeposit", 0L));
        long bonusChip = readLong(rule.getParamsJson(), "bonusChip", 0L);
        long amount = order.getAmount() == null ? 0L : order.getAmount().longValue();
        if (bonusChip <= 0L || amount < minAmount) {
            return 0L;
        }

        if (!isEligible(rule.getRuleType(), order)) {
            return 0L;
        }

        wallet.setAvailableBalance(nvl(wallet.getAvailableBalance()) + bonusChip);
        wallet.setLifetimeEarned(nvl(wallet.getLifetimeEarned()) + bonusChip);

        WalletLedgerEntryEntity ledger = new WalletLedgerEntryEntity();
        ledger.setWallet(wallet);
        ledger.setType("BONUS");
        ledger.setDirection("CREDIT");
        ledger.setAmount(bonusChip);
        ledger.setRefType("PROMOTION");
        ledger.setRefId(promotion.getId());
        ledger.setIdempotencyKey("PROMO_DEP_" + promotion.getCode() + "_" + order.getId());
        ledger.setCreatedAt(LocalDateTime.now());
        walletLedgerEntryRepository.save(ledger);

        long wagerMultiplier = Math.max(0L, readLong(rule.getParamsJson(), "wagerMultiplier", 0L));
        long requiredWager = calculateBaseDepositChip(order) * wagerMultiplier;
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

    private boolean isEligible(String ruleType, DepositOrderEntity order) {
        if (ruleType == null || ruleType.isBlank()) {
            return false;
        }
        Long userId = order.getUser().getId();
        long orderId = order.getId();

        return switch (ruleType) {
            case "FIRST_DEPOSIT" -> countSuccessfulDeposits(userId, orderId) == 0L;
            case "DAILY_FIRST_DEPOSIT" -> countSuccessfulDepositsOnDate(userId, order.getCompletedAt(), orderId) == 0L;
            case "WEEKEND_DEPOSIT" -> isWeekend(order.getCompletedAt());
            case "DEPOSIT_AMOUNT", "RELOAD_DEPOSIT" -> true;
            default -> false;
        };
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
        if (order.getDepositPackage() != null && order.getDepositPackage().getChipAmount() != null) {
            return order.getDepositPackage().getChipAmount();
        }
        return order.getAmount() == null ? 0L : order.getAmount().longValue() / 1000L;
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

    private long nvl(Long value) {
        return value == null ? 0L : value;
    }
}
