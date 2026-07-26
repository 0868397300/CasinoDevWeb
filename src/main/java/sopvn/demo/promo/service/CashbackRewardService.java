package sopvn.demo.promo.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.core.entity.UserEntity;
import sopvn.demo.core.repository.UserRepository;
import sopvn.demo.payment.service.WagerRequirementService;
import sopvn.demo.promo.entity.PromotionClaimEntity;
import sopvn.demo.promo.entity.PromotionEntity;
import sopvn.demo.promo.entity.PromotionRuleEntity;
import sopvn.demo.promo.repository.CashbackHistoryRepository;
import sopvn.demo.promo.repository.PromotionClaimRepository;
import sopvn.demo.promo.repository.PromotionRepository;
import sopvn.demo.promo.repository.PromotionRuleRepository;
import sopvn.demo.wallet.entity.WalletEntity;
import sopvn.demo.wallet.entity.WalletLedgerEntryEntity;
import sopvn.demo.wallet.repository.WalletLedgerEntryRepository;
import sopvn.demo.wallet.repository.WalletRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Nhiệm vụ hoàn trả theo từng game, tận dụng promotion/rule/claim và ledger có sẵn.
 * Không cần thêm bảng hoặc cột database.
 */
@Service
public class CashbackRewardService {

    private static final Logger log = LoggerFactory.getLogger(CashbackRewardService.class);
    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Pattern PERCENT_IN_CODE = Pattern.compile("(\\d{1,3})");

    /** 100 CHIP = 100.000đ khi 1 CHIP = 1.000đ. */
    @Value("${app.cashback.min-turnover-chip:100}")
    private long cashbackMinTurnoverChip;

    /** Sau khi nhận, chỉ cược lại 10% tiền hoàn trả tại đúng game. */
    @Value("${app.withdraw.cashback-wager-percent:10}")
    private long cashbackWagerPercent;

    private final PromotionRepository promotionRepository;
    private final PromotionRuleRepository promotionRuleRepository;
    private final PromotionClaimRepository promotionClaimRepository;
    private final UserRepository userRepository;
    private final WalletRepository walletRepository;
    private final WalletLedgerEntryRepository walletLedgerEntryRepository;
    private final WagerRequirementService wagerRequirementService;
    private final CashbackHistoryRepository cashbackHistoryRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @PersistenceContext(unitName = "core")
    private EntityManager coreEm;


    public CashbackRewardService(PromotionRepository promotionRepository,
                                 PromotionRuleRepository promotionRuleRepository,
                                 PromotionClaimRepository promotionClaimRepository,
                                 UserRepository userRepository,
                                 WalletRepository walletRepository,
                                 WalletLedgerEntryRepository walletLedgerEntryRepository,
                                 WagerRequirementService wagerRequirementService,
                                 CashbackHistoryRepository cashbackHistoryRepository) {
        this.promotionRepository = promotionRepository;
        this.promotionRuleRepository = promotionRuleRepository;
        this.promotionClaimRepository = promotionClaimRepository;
        this.userRepository = userRepository;
        this.walletRepository = walletRepository;
        this.walletLedgerEntryRepository = walletLedgerEntryRepository;
        this.wagerRequirementService = wagerRequirementService;
        this.cashbackHistoryRepository = cashbackHistoryRepository;
    }

    public static boolean isCashbackPromotion(PromotionEntity promotion) {
        if (promotion == null) {
            return false;
        }
        String value = ((promotion.getCode() == null ? "" : promotion.getCode()) + " "
                + (promotion.getName() == null ? "" : promotion.getName()) + " "
                + (promotion.getDescription() == null ? "" : promotion.getDescription()))
                .toUpperCase(Locale.ROOT);
        return value.contains("CASHBACK") || value.contains("REBATE")
                || value.contains("HOÀN TRẢ") || value.contains("HOAN TRA")
                || value.contains("HOÀN TIỀN") || value.contains("HOAN TIEN");
    }

    @Transactional
    public CashbackCenterVm build(long userId) {
        WagerRequirementService.WagerSummary wagerSummary = wagerRequirementService.refreshAndSummarize(userId);
        CashbackConfig config = findConfig();
        CashbackCenterVm page = new CashbackCenterVm();
        // Việc hiển thị thua ròng chỉ phụ thuộc vào History DB. Tiến độ cược
        // mở khóa có thể tạm giữ giá trị gần nhất nếu WagerRequirementService lỗi,
        // nhưng không được làm mất toàn bộ số tiền thua đã đối soát.
        page.historyAvailable = isHistoryAvailable();

        if (config == null) {
            page.active = false;
            page.message = "Chưa có chương trình hoàn trả đang hoạt động.";
            return page;
        }

        page.active = true;
        page.promotionId = config.promotion().getId();
        page.promotionCode = config.promotion().getCode();
        page.promotionName = config.promotion().getName();
        page.description = config.promotion().getDescription();
        page.percent = config.percent();
        page.minTurnover = config.minTurnover();
        page.minLoss = config.minLoss();
        page.maxReward = config.maxReward();
        page.wagerPercent = config.wagerPercent();
        page.maxClaimsPerPeriod = config.maxClaimsPerPeriod();
        page.periodStart = config.period().start();
        page.periodEnd = config.period().end();
        page.periodLabel = "Tuần " + formatDate(page.periodStart) + " - "
                + formatDate(page.periodEnd.minusSeconds(1));

        if (!page.historyAvailable) {
            page.message = "Không đọc được History Database nên hệ thống tạm khóa nhận hoàn trả để tránh tính sai.";
            return page;
        }

        List<GameStat> stats = loadGameStats(userId, config.period());
        Map<Long, PromotionClaimEntity> claimByGame = loadPeriodClaims(userId, config);
        page.claimedCount = claimByGame.size();
        page.remainingClaimSlots = config.maxClaimsPerPeriod() <= 0
                ? Integer.MAX_VALUE
                : Math.max(0, config.maxClaimsPerPeriod() - page.claimedCount);

        Map<Long, WagerRequirementService.GameWagerDetail> wagerByClaim = new HashMap<>();
        for (WagerRequirementService.GameWagerDetail detail : wagerSummary.cashbackDetails()) {
            if (detail.claimId() != null) {
                wagerByClaim.put(detail.claimId(), detail);
            }
        }

        for (GameStat stat : stats) {
            CashbackGameVm row = new CashbackGameVm();
            row.gameId = stat.gameId();
            row.gameName = resolveGameName(stat.gameId());
            row.turnover = stat.turnover();
            row.payout = stat.payout();
            row.netLoss = stat.netLoss();
            row.turnoverRemaining = Math.max(0L, config.minTurnover() - row.turnover);
            row.lossRemaining = Math.max(0L, config.minLoss() - row.netLoss);
            // Hoàn tiền chỉ tính trên phần thua ròng: tổng cược trừ tổng payout.
            row.rewardChip = calculateReward(row.netLoss, config);
            row.eligible = row.turnoverRemaining <= 0L
                    && row.lossRemaining <= 0L
                    && row.rewardChip > 0L;

            PromotionClaimEntity claim = claimByGame.get(row.gameId);
            if (claim != null) {
                row.claimed = true;
                row.claimId = claim.getId();
                row.claimedAt = claim.getClaimAt();
                row.rewardChip = nvl(claim.getGrantedChip());
                row.requiredWager = nvl(claim.getRequiredWager());
                row.currentWager = Math.min(nvl(claim.getCurrentWager()), row.requiredWager);
                row.remainingWager = Math.max(0L, row.requiredWager - row.currentWager);
                row.wageringCompleted = row.remainingWager <= 0L;

                WagerRequirementService.GameWagerDetail live = wagerByClaim.get(claim.getId());
                if (live != null) {
                    row.requiredWager = live.required();
                    row.currentWager = live.current();
                    row.remainingWager = live.remaining();
                    row.wageringCompleted = live.remaining() <= 0L;
                }
            }

            row.wagerProgressPercent = row.requiredWager <= 0L
                    ? 100
                    : (int) Math.min(100L, (row.currentWager * 100L) / row.requiredWager);

            if (row.claimed) {
                row.status = row.wageringCompleted ? "COMPLETED" : "WAGERING";
                row.statusLabel = row.wageringCompleted ? "Đã đủ cược" : "Đang cược hoàn trả";
            } else if (page.remainingClaimSlots <= 0) {
                row.status = "LIMITED";
                row.statusLabel = "Đã hết lượt nhận kỳ này";
            } else if (row.eligible) {
                row.status = "CLAIMABLE";
                row.statusLabel = "Có thể nhận";
                page.claimableCount++;
            } else {
                row.status = "IN_PROGRESS";
                row.statusLabel = "Đang làm nhiệm vụ";
            }
            page.rows.add(row);
        }

        page.rows.sort(Comparator
                .comparing((CashbackGameVm r) -> !r.claimed)
                .thenComparing(r -> !r.eligible)
                .thenComparingLong(r -> -r.turnover));

        // Nút "MỞ THƯỞNG" trên thẻ lớn nhận trực tiếp phần thưởng đủ điều kiện đầu tiên.
        // Nếu có nhiều game đủ điều kiện, sau mỗi lần nhận trang tải lại và tự chọn phần tiếp theo.
        if (page.remainingClaimSlots > 0) {
            page.rows.stream()
                    .filter(row -> !row.claimed && row.eligible)
                    .findFirst()
                    .ifPresent(row -> {
                        page.featuredClaimGameId = row.gameId;
                        page.featuredClaimGameName = row.gameName;
                        page.featuredClaimRewardChip = row.rewardChip;
                    });
        }
        return page;
    }

    @Transactional
    public String claim(long userId, long gameId) {
        if (gameId <= 0L) {
            throw new IllegalArgumentException("Game nhận hoàn trả không hợp lệ.");
        }

        CashbackConfig config = findConfig();
        if (config == null) {
            throw new IllegalArgumentException("Chương trình hoàn trả đang tắt hoặc đã hết hạn.");
        }

        // Khóa ví để hai request nhận cùng lúc được xử lý nối tiếp.
        WalletEntity wallet = walletRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy ví của người chơi."));
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalStateException("Không tìm thấy người chơi."));

        if (!isHistoryAvailable()) {
            throw new IllegalStateException("History Database đang lỗi. Hệ thống tạm khóa nhận hoàn trả để tránh cộng thưởng sai.");
        }

        Map<Long, PromotionClaimEntity> existing = loadPeriodClaims(userId, config);
        if (existing.containsKey(gameId)) {
            throw new IllegalArgumentException("Bạn đã nhận hoàn trả của game này trong kỳ hiện tại.");
        }
        if (config.maxClaimsPerPeriod() > 0 && existing.size() >= config.maxClaimsPerPeriod()) {
            throw new IllegalArgumentException("Bạn đã nhận đủ " + config.maxClaimsPerPeriod()
                    + " lượt hoàn trả trong kỳ hiện tại.");
        }

        GameStat stat = loadGameStats(userId, config.period()).stream()
                .filter(item -> item.gameId() == gameId)
                .findFirst()
                .orElse(new GameStat(gameId, 0L, 0L, 0L));

        if (stat.turnover() < config.minTurnover()) {
            throw new IllegalArgumentException("Bạn cần cược thêm "
                    + formatChip(config.minTurnover() - stat.turnover()) + " CHIP ở game "
                    + resolveGameName(gameId) + " để đạt nhiệm vụ hoàn trả.");
        }
        if (stat.netLoss() < config.minLoss()) {
            throw new IllegalArgumentException("Bạn cần thua ròng thêm "
                    + formatChip(config.minLoss() - stat.netLoss()) + " CHIP ở game "
                    + resolveGameName(gameId) + " để đạt điều kiện hoàn trả.");
        }
        long reward = calculateReward(stat.netLoss(), config);
        if (reward <= 0L) {
            throw new IllegalArgumentException("Game này chưa phát sinh thua ròng nên chưa có tiền hoàn trả.");
        }

        LocalDateTime now = LocalDateTime.now();
        long requiredWager = percentageOf(reward, config.wagerPercent());
        PromotionClaimEntity claim = new PromotionClaimEntity();
        claim.setPromotion(config.promotion());
        claim.setUser(user);
        claim.setClaimAt(now);
        claim.setGrantedChip(reward);
        claim.setRefType(WagerRequirementService.REF_CASHBACK_GAME);
        claim.setRefId(gameId);
        claim.setRequiredWager(requiredWager);
        claim.setCurrentWager(0L);
        claim.setWageringStatus(requiredWager > 0L ? "LOCKED" : "COMPLETED");
        // Không đặt expires_at để người chơi không thể chờ hết hạn rồi rút bỏ qua doanh số.
        claim.setExpiresAt(null);
        promotionClaimRepository.save(claim);

        String idempotencyKey = "CASHBACK_CLAIM_" + claim.getId();
        if (!walletLedgerEntryRepository.existsByIdempotencyKey(idempotencyKey)) {
            wallet.setAvailableBalance(safeAdd(nvl(wallet.getAvailableBalance()), reward));
            wallet.setLifetimeEarned(safeAdd(nvl(wallet.getLifetimeEarned()), reward));
            walletRepository.save(wallet);

            WalletLedgerEntryEntity ledger = new WalletLedgerEntryEntity();
            ledger.setWallet(wallet);
            ledger.setType("CASHBACK");
            ledger.setDirection("CREDIT");
            ledger.setAmount(reward);
            ledger.setRefType("PROMOTION_CLAIM");
            ledger.setRefId(claim.getId());
            ledger.setIdempotencyKey(idempotencyKey);
            ledger.setCreatedAt(now);
            walletLedgerEntryRepository.save(ledger);
        }

        return "Đã nhận " + formatChip(reward) + " CHIP hoàn trả từ game "
                + resolveGameName(gameId) + ". Bạn phải cược đủ "
                + formatChip(requiredWager) + " CHIP tại đúng game này trước khi rút tiền.";
    }

    private CashbackConfig findConfig() {
        List<PromotionEntity> active = promotionRepository.findActiveNow();
        if (active == null) {
            return null;
        }
        for (PromotionEntity promotion : active) {
            List<PromotionRuleEntity> rules = promotionRuleRepository
                    .findByPromotion_IdOrderByIdAsc(promotion.getId());
            PromotionRuleEntity rule = rules == null || rules.isEmpty() ? null : rules.get(0);

            // A legacy deposit promotion may still have a code/name containing
            // REBATE or CASHBACK. Its explicit DEPOSIT rule must never be treated
            // as a loss-cashback program.
            if (!isCashbackConfig(promotion, rule)) {
                continue;
            }
            String json = rule == null ? "{}" : rule.getParamsJson();

            long percent = Math.max(0L, Math.min(100L,
                    readLong(json, "cashbackPercent",
                            readLong(json, "rebatePercent",
                                    readLong(json, "bonusPercent",
                                            percentFromCode(promotion.getCode(), 1L))))));

            // Dùng rule khi có; property chỉ là giá trị dự phòng.
            long minTurnover = Math.max(0L,
                    readLong(json, "minTurnoverChip",
                            readLong(json, "minBetChip", cashbackMinTurnoverChip)));
            long minLoss = Math.max(1L,
                    readLong(json, "minLossChip", readLong(json, "minNetLossChip", 1L)));
            long maxReward = readLong(json, "maxRewardChip",
                    readLong(json, "maxBonusChip", readLong(json, "bonusChip", 0L)));
            // Không dùng multiplier 1x cũ vì 1 CHIP = 1.000đ.
            // Nghĩa vụ mở khóa được cấu hình theo phần trăm tiền hoàn trả.
            long wagerPercent = Math.max(0L, Math.min(100L, cashbackWagerPercent));
            int maxClaims = rule == null || rule.getMaxClaimsPerUser() == null
                    ? 1 : Math.max(0, rule.getMaxClaimsPerUser());

            return new CashbackConfig(
                    promotion,
                    rule,
                    percent,
                    minTurnover,
                    Math.max(0L, minLoss),
                    Math.max(0L, maxReward),
                    wagerPercent,
                    maxClaims,
                    currentWeeklyPeriod()
            );
        }
        return null;
    }


    private boolean isCashbackConfig(PromotionEntity promotion, PromotionRuleEntity rule) {
        String ruleType = rule == null || rule.getRuleType() == null
                ? ""
                : rule.getRuleType().trim().toUpperCase(Locale.ROOT);

        if (ruleType.contains("DEPOSIT")) {
            return false;
        }
        if (ruleType.contains("CASHBACK")
                || ruleType.contains("REBATE")
                || "LOSS_REBATE".equals(ruleType)
                || "LOSS_CASHBACK".equals(ruleType)) {
            return true;
        }
        return isCashbackPromotion(promotion);
    }

    private List<GameStat> loadGameStats(long userId, Period period) {
        try {
            LocalDateTime startUtc = toUtc(period.start());
            LocalDateTime endUtc = toUtc(period.end());
            return cashbackHistoryRepository
                    .loadSettledGameStats(userId, startUtc, endUtc)
                    .stream()
                    .map(row -> new GameStat(
                            row.gameId(),
                            row.turnover(),
                            row.payout(),
                            row.netLoss()
                    ))
                    .toList();
        } catch (Exception ex) {
            log.error("Không thể đọc cược đã chốt để tính hoàn tiền cho user {}", userId, ex);
            return List.of();
        }
    }

    private Map<Long, PromotionClaimEntity> loadPeriodClaims(long userId, CashbackConfig config) {
        Map<Long, PromotionClaimEntity> result = new HashMap<>();
        List<PromotionClaimEntity> claims = promotionClaimRepository.findProgressByUserId(userId);
        if (claims == null) {
            return result;
        }
        for (PromotionClaimEntity claim : claims) {
            if (claim.getPromotion() == null
                    || !config.promotion().getId().equals(claim.getPromotion().getId())
                    || !WagerRequirementService.REF_CASHBACK_GAME.equalsIgnoreCase(claim.getRefType())
                    || claim.getRefId() == null
                    || claim.getClaimAt() == null
                    || claim.getClaimAt().isBefore(config.period().start())
                    || !claim.getClaimAt().isBefore(config.period().end())) {
                continue;
            }
            result.putIfAbsent(claim.getRefId(), claim);
        }
        return result;
    }

    private boolean isHistoryAvailable() {
        try {
            return cashbackHistoryRepository.isAvailable();
        } catch (Exception ex) {
            log.error("History DB không sẵn sàng cho tính năng hoàn tiền", ex);
            return false;
        }
    }

    private String resolveGameName(long gameId) {
        try {
            Object value = coreEm.createNativeQuery("SELECT TOP 1 name FROM game.games WHERE id = ?")
                    .setParameter(1, gameId)
                    .getSingleResult();
            return value == null ? "Game #" + gameId : String.valueOf(value);
        } catch (Exception ex) {
            return "Game #" + gameId;
        }
    }

    private long calculateReward(long netLoss, CashbackConfig config) {
        long reward = (Math.max(0L, netLoss) * config.percent()) / 100L;
        return config.maxReward() > 0L ? Math.min(reward, config.maxReward()) : reward;
    }

    private Period currentWeeklyPeriod() {
        LocalDate today = LocalDate.now(VIETNAM_ZONE);
        LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return new Period(monday.atStartOfDay(), monday.plusDays(7).atStartOfDay());
    }

    private LocalDateTime toUtc(LocalDateTime vietnamLocalDateTime) {
        return vietnamLocalDateTime
                .atZone(VIETNAM_ZONE)
                .withZoneSameInstant(ZoneOffset.UTC)
                .toLocalDateTime();
    }

    private long readLong(String json, String field, long fallback) {
        if (json == null || json.isBlank()) {
            return fallback;
        }
        try {
            JsonNode root = objectMapper.readTree(json);
            return !root.has(field) || root.get(field).isNull() ? fallback : root.get(field).asLong(fallback);
        } catch (Exception ex) {
            return fallback;
        }
    }

    private long percentFromCode(String code, long fallback) {
        Matcher matcher = PERCENT_IN_CODE.matcher(code == null ? "" : code);
        if (!matcher.find()) {
            return fallback;
        }
        try {
            return Long.parseLong(matcher.group(1));
        } catch (NumberFormatException ex) {
            return fallback;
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
        return Math.max(1L, (amount * safePercent) / 100L);
    }

    private long safeAdd(long left, long right) {
        if (right > 0L && left > Long.MAX_VALUE - right) {
            return Long.MAX_VALUE;
        }
        return left + right;
    }

    private long nvl(Long value) {
        return value == null ? 0L : Math.max(0L, value);
    }

    private long toLong(Object value) {
        return value instanceof Number number ? number.longValue() : 0L;
    }

    private String formatChip(long value) {
        return String.format(Locale.US, "%,d", Math.max(0L, value)).replace(',', '.');
    }

    private String formatDate(LocalDateTime value) {
        return value == null ? "" : String.format("%02d/%02d/%04d",
                value.getDayOfMonth(), value.getMonthValue(), value.getYear());
    }

    private record Period(LocalDateTime start, LocalDateTime end) {
    }

    private record CashbackConfig(PromotionEntity promotion,
                                  PromotionRuleEntity rule,
                                  long percent,
                                  long minTurnover,
                                  long minLoss,
                                  long maxReward,
                                  long wagerPercent,
                                  int maxClaimsPerPeriod,
                                  Period period) {
    }

    private record GameStat(long gameId, long turnover, long payout, long netLoss) {
    }

    public static class CashbackCenterVm {
        public boolean active;
        public boolean historyAvailable;
        public Long promotionId;
        public String promotionCode;
        public String promotionName;
        public String description;
        public long percent;
        public long minTurnover;
        public long minLoss;
        public long maxReward;
        public long wagerPercent;
        public int maxClaimsPerPeriod;
        public int claimedCount;
        public int remainingClaimSlots;
        public long claimableCount;
        public Long featuredClaimGameId;
        public String featuredClaimGameName;
        public long featuredClaimRewardChip;
        public LocalDateTime periodStart;
        public LocalDateTime periodEnd;
        public String periodLabel;
        public String message;
        public List<CashbackGameVm> rows = new ArrayList<>();
    }

    public static class CashbackGameVm {
        public Long gameId;
        public String gameName;
        public long turnover;
        public long payout;
        public long netLoss;
        public long turnoverRemaining;
        public long lossRemaining;
        public long rewardChip;
        public boolean eligible;
        public boolean claimed;
        public Long claimId;
        public LocalDateTime claimedAt;
        public long requiredWager;
        public long currentWager;
        public long remainingWager;
        public int wagerProgressPercent;
        public boolean wageringCompleted;
        public String status;
        public String statusLabel;
    }
}
