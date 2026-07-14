package sopvn.demo.promo.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.payment.entity.DepositPackageEntity;
import sopvn.demo.payment.service.WagerRequirementService;
import sopvn.demo.payment.repository.DepositPackageRepository;
import sopvn.demo.promo.entity.MissionEntity;
import sopvn.demo.promo.entity.MissionProgressEntity;
import sopvn.demo.promo.entity.PromotionClaimEntity;
import sopvn.demo.promo.entity.PromotionEntity;
import sopvn.demo.promo.entity.PromotionRuleEntity;
import sopvn.demo.promo.repository.MissionProgressRepository;
import sopvn.demo.promo.repository.MissionRepository;
import sopvn.demo.promo.repository.PromotionClaimRepository;
import sopvn.demo.promo.repository.PromotionRepository;
import sopvn.demo.promo.repository.PromotionRuleRepository;
import sopvn.demo.promo.viewmodel.PromotionCardVm;
import sopvn.demo.promo.viewmodel.PromotionDetailVm;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class PromotionPageService {

    private static final DateTimeFormatter VI_DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final PromotionRepository promotionRepository;
    private final PromotionRuleRepository promotionRuleRepository;
    private final DepositPackageRepository depositPackageRepository;
    private final PromotionClaimRepository promotionClaimRepository;
    private final MissionRepository missionRepository;
    private final MissionProgressRepository missionProgressRepository;
    private final PromotionRewardService promotionRewardService;
    private final WagerRequirementService wagerRequirementService;

    @PersistenceContext(unitName = "core")
    private EntityManager coreEm;

    private final ObjectMapper objectMapper = new ObjectMapper();

    public PromotionPageService(PromotionRepository promotionRepository,
                                PromotionRuleRepository promotionRuleRepository,
                                DepositPackageRepository depositPackageRepository,
                                PromotionClaimRepository promotionClaimRepository,
                                MissionRepository missionRepository,
                                MissionProgressRepository missionProgressRepository,
                                PromotionRewardService promotionRewardService,
                                WagerRequirementService wagerRequirementService) {
        this.promotionRepository = promotionRepository;
        this.promotionRuleRepository = promotionRuleRepository;
        this.depositPackageRepository = depositPackageRepository;
        this.promotionClaimRepository = promotionClaimRepository;
        this.missionRepository = missionRepository;
        this.missionProgressRepository = missionProgressRepository;
        this.promotionRewardService = promotionRewardService;
        this.wagerRequirementService = wagerRequirementService;
    }

    @Transactional(readOnly = true)
    public List<PromotionCardVm> getActivePromotionCards() {
        List<PromotionEntity> promotions = promotionRepository.findActiveNow();
        List<PromotionCardVm> cards = new ArrayList<>();

        if (promotions == null || promotions.isEmpty()) {
            return cards;
        }

        for (PromotionEntity promotion : promotions) {
            cards.add(toCard(promotion));
        }

        return cards;
    }

    @Transactional(readOnly = true)
    public List<PromotionCardVm> getDepositPromotionCards(Long userId) {
        List<PromotionEntity> promotions = promotionRepository.findActiveNow();
        List<PromotionCardVm> cards = new ArrayList<>();

        if (promotions == null || promotions.isEmpty()) {
            return cards;
        }

        for (PromotionEntity promotion : promotions) {
            if (CashbackRewardService.isCashbackPromotion(promotion)) {
                continue;
            }
            PromotionCardVm card = toCard(promotion);
            PromotionRewardService.PromotionAvailability availability =
                    promotionRewardService.getPromotionAvailability(userId, promotion.getId());
            card.availableForUser = availability.eligible();
            card.availabilityText = availability.message();
            cards.add(card);
        }

        return cards;
    }

    @Transactional(readOnly = true)
    public PromotionDetailVm getPromotionDetail(String code) {
        return getPromotionDetail(code, null);
    }

    @Transactional(readOnly = true)
    public PromotionDetailVm getPromotionDetail(String code, Long userId) {
        PromotionEntity promotion = promotionRepository.findByCodeIgnoreCase(code)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy khuyến mãi: " + code));

        PromotionDetailVm vm = toDetail(promotion);

        PromotionRuleEntity firstRule = firstRuleOf(promotion.getId());
        fillRuleExplain(vm, promotion, firstRule, userId);

        fillSteps(vm);
        fillNotes(vm);

        return vm;
    }

    @Transactional(readOnly = true)
    public List<DepositPackageEntity> getActiveDepositPackages() {
        List<DepositPackageEntity> packages = depositPackageRepository.findByIsActiveTrueOrderByPriceAmountAsc();
        return packages == null ? Collections.emptyList() : packages;
    }

    @Transactional
    public PromotionClaimProgressPageVm getClaimProgress(Long userId) {
        wagerRequirementService.refreshAndSummarize(userId == null ? 0L : userId);
        PromotionClaimProgressPageVm page = new PromotionClaimProgressPageVm();

        List<PromotionClaimEntity> claims = promotionClaimRepository.findProgressByUserId(userId);

        if (claims == null || claims.isEmpty()) {
            return page;
        }

        for (PromotionClaimEntity claim : claims) {
            PromotionClaimProgressVm row = toClaimProgressRow(claim);

            page.rows.add(row);
            page.totalCount++;

            if ("COMPLETED".equalsIgnoreCase(row.wageringStatus)
                    || "NOT_REQUIRED".equalsIgnoreCase(row.wageringStatus)) {
                page.completedCount++;
            } else if ("EXPIRED".equalsIgnoreCase(row.wageringStatus)) {
                page.expiredCount++;
            } else {
                page.pendingCount++;
            }
        }

        return page;
    }

    @Transactional(readOnly = true)
    public MissionCenterPageVm getMissionCenter(Long userId) {
        MissionCenterPageVm page = new MissionCenterPageVm();

        List<MissionEntity> missions = missionRepository.findByIsActiveTrueOrderByPeriodAscIdDesc();
        List<MissionProgressEntity> progresses = missionProgressRepository.findByUser_IdOrderByUpdatedAtDesc(userId);

        Map<Long, MissionProgressEntity> progressMap = new HashMap<>();

        if (progresses != null) {
            for (MissionProgressEntity p : progresses) {
                if (p.getMission() != null && p.getMission().getId() != null) {
                    progressMap.put(p.getMission().getId(), p);
                }
            }
        }

        if (missions == null || missions.isEmpty()) {
            return page;
        }

        for (MissionEntity mission : missions) {
            MissionCenterVm row = toMissionCenterRow(mission, progressMap.get(mission.getId()));

            page.rows.add(row);
            page.totalCount++;

            if ("DAILY".equalsIgnoreCase(row.period)) {
                page.dailyCount++;
            } else if ("WEEKLY".equalsIgnoreCase(row.period)) {
                page.weeklyCount++;
            } else if ("MONTHLY".equalsIgnoreCase(row.period)) {
                page.monthlyCount++;
            }

            if ("COMPLETED".equalsIgnoreCase(row.status)) {
                page.completedCount++;
            } else if ("CLAIMED".equalsIgnoreCase(row.status)) {
                page.claimedCount++;
            } else {
                page.inProgressCount++;
            }
        }

        return page;
    }

    private PromotionCardVm toCard(PromotionEntity promotion) {
        PromotionCardVm vm = new PromotionCardVm();

        vm.id = promotion.getId();
        vm.code = safeText(promotion.getCode(), "PROMO");
        vm.name = safeText(promotion.getName(), "Khuyến mãi");

        vm.thumbnailUrl = normalizeAsset(promotion.getThumbnailUrl(), vm.code);
        vm.bannerUrl = normalizeAsset(promotion.getBannerUrl(), vm.code);

        vm.description = safeText(
                promotion.getDescription(),
                "Chương trình ưu đãi đang được mở. Xem điều kiện chi tiết trước khi tham gia."
        );

        vm.shortDescription = abbreviate(vm.description, 132);

        vm.startAt = promotion.getStartAt();
        vm.endAt = promotion.getEndAt();
        vm.activeNow = isActiveNow(promotion);
        vm.timeText = timeText(vm.startAt, vm.endAt);

        PromotionRuleEntity firstRule = firstRuleOf(promotion.getId());

        vm.badge = badgeFor(firstRule);
        vm.rewardText = rewardText(firstRule);
        vm.conditionText = conditionText(firstRule);
        vm.accentClass = accentClass(firstRule);
        if (CashbackRewardService.isCashbackPromotion(promotion)) {
            vm.badge = "Hoàn trả";
            vm.rewardText = "Hoàn trả 1% tổng cược theo game";
            vm.conditionText = "Đạt tổng cược tối thiểu theo từng game; nhận 1% tổng cược tại mục Hoàn trả";
            vm.accentClass = "is-red";
        }

        if (firstRule != null) {
            vm.ruleType = safeText(firstRule.getRuleType(), "UNKNOWN");
            vm.minAmount = readLong(firstRule.getParamsJson(), "minAmount",
                    readLong(firstRule.getParamsJson(), "minDeposit", 0L));
            vm.bonusChip = readLong(firstRule.getParamsJson(), "bonusChip", 0L);
            vm.bonusPercent = readLong(firstRule.getParamsJson(), "bonusPercent", 0L);
            vm.maxBonusChip = readLong(firstRule.getParamsJson(), "maxBonusChip", 0L);
        }

        return vm;
    }

    private PromotionDetailVm toDetail(PromotionEntity promotion) {
        PromotionCardVm base = toCard(promotion);

        PromotionDetailVm vm = new PromotionDetailVm();

        vm.id = base.id;
        vm.code = base.code;
        vm.name = base.name;

        vm.thumbnailUrl = base.thumbnailUrl;
        vm.bannerUrl = base.bannerUrl;
        vm.description = base.description;
        vm.shortDescription = base.shortDescription;

        vm.badge = base.badge;
        vm.rewardText = base.rewardText;
        vm.conditionText = base.conditionText;
        vm.accentClass = base.accentClass;
        vm.timeText = base.timeText;
        vm.activeNow = base.activeNow;

        vm.startAt = base.startAt;
        vm.endAt = base.endAt;

        vm.heroTitle = base.name;
        vm.heroSubtitle = base.rewardText != null ? base.rewardText : "Ưu đãi đang áp dụng";
        vm.stepsTitle = "Cách nhận ưu đãi";

        return vm;
    }

    private PromotionClaimProgressVm toClaimProgressRow(PromotionClaimEntity claim) {
        PromotionClaimProgressVm vm = new PromotionClaimProgressVm();

        vm.id = claim.getId();

        vm.promotionId = claim.getPromotion() != null ? claim.getPromotion().getId() : null;
        vm.promotionCode = claim.getPromotion() != null ? claim.getPromotion().getCode() : "";
        vm.promotionName = claim.getPromotion() != null ? claim.getPromotion().getName() : "Khuyến mãi";

        vm.claimAt = claim.getClaimAt();
        vm.expiresAt = claim.getExpiresAt();
        vm.refType = claim.getRefType();
        vm.refId = claim.getRefId();
        if (WagerRequirementService.REF_CASHBACK_GAME.equalsIgnoreCase(vm.refType)) {
            vm.scopeText = "Chỉ cược tại " + resolveGameName(vm.refId) + " mới được tính";
        } else {
            vm.scopeText = "Cược tại game nào cũng được tính";
        }

        vm.grantedChip = safeLong(claim.getGrantedChip());
        vm.requiredWager = safeLong(claim.getRequiredWager());
        vm.currentWager = safeLong(claim.getCurrentWager());
        vm.remainingWager = Math.max(0L, vm.requiredWager - vm.currentWager);

        vm.wageringStatus = safeText(claim.getWageringStatus(), "LOCKED");
        vm.statusLabel = wageringStatusLabel(vm.wageringStatus);
        vm.statusClass = wageringStatusClass(vm.wageringStatus);

        if (vm.requiredWager <= 0) {
            vm.progressPercent = 100;
        } else {
            long percent = (vm.currentWager * 100L) / vm.requiredWager;
            vm.progressPercent = (int) Math.max(0, Math.min(100, percent));
        }

        return vm;
    }

    private MissionCenterVm toMissionCenterRow(MissionEntity mission, MissionProgressEntity progress) {
        MissionCenterVm vm = new MissionCenterVm();

        vm.id = mission.getId();
        vm.code = safeText(mission.getCode(), "MISSION");
        vm.name = safeText(mission.getName(), "Nhiệm vụ");
        vm.thumbnailUrl = normalizeMissionAsset(mission.getThumbnailUrl(), vm.code);
        vm.bannerUrl = normalizeMissionAsset(mission.getBannerUrl(), vm.code);
        vm.period = safeText(mission.getPeriod(), "DAILY");
        vm.periodLabel = missionPeriodLabel(vm.period);
        vm.rewardChip = safeLong(mission.getRewardChip());
        vm.targetJson = safeText(mission.getTargetJson(), "{}");

        vm.targetType = readText(vm.targetJson, "type", "UNKNOWN");
        vm.targetValue = readLong(vm.targetJson, "target", 0L);
        vm.description = readText(vm.targetJson, "description", "");
        vm.targetLabel = missionTargetLabel(vm.targetJson, vm.targetType, vm.targetValue);

        if (progress != null) {
            vm.progressJson = safeText(progress.getProgressJson(), "{}");
            vm.status = safeText(progress.getStatus(), "IN_PROGRESS");
            vm.updatedAt = progress.getUpdatedAt();
            vm.currentValue = missionCurrentValue(vm.progressJson, vm.targetType);
            vm.progressText = missionProgressText(vm.progressJson, vm.targetType, vm.currentValue, vm.targetValue);
        } else {
            vm.progressJson = "{}";
            vm.status = "NOT_STARTED";
            vm.currentValue = 0L;
            vm.progressText = "Chưa bắt đầu";
        }

        vm.statusLabel = missionStatusLabel(vm.status);
        vm.statusClass = missionStatusClass(vm.status);

        if ("COMPLETED".equalsIgnoreCase(vm.status) || "CLAIMED".equalsIgnoreCase(vm.status)) {
            vm.progressPercent = 100;
        } else if ("LEADERBOARD_RANK".equalsIgnoreCase(vm.targetType)) {
            vm.progressPercent = 0;
        } else if (vm.targetValue <= 0) {
            vm.progressPercent = "LOGIN".equalsIgnoreCase(vm.targetType) && progress != null ? 100 : 0;
        } else {
            long percent = (vm.currentValue * 100L) / vm.targetValue;
            vm.progressPercent = (int) Math.max(0, Math.min(100, percent));
        }

        return vm;
    }

    private void fillSteps(PromotionDetailVm vm) {
        String ruleType = vm.badge == null ? "" : vm.badge.toUpperCase(Locale.ROOT);

        vm.steps.add("Đăng nhập tài khoản và mở khu vực nạp tiền hoặc trang khuyến mãi.");
        vm.steps.add("Đọc kỹ điều kiện áp dụng, thời hạn và số tiền nạp tối thiểu nếu có.");
        vm.steps.add("Tạo đơn nạp hợp lệ theo đúng điều kiện của chương trình.");

        if (ruleType.contains("NẠP ĐẦU")) {
            vm.steps.add("Khi đơn nạp đầu tiên của tài khoản thành công, thưởng sẽ được cộng tự động vào ví CHIP.");
        } else if (ruleType.contains("MỖI NGÀY")) {
            vm.steps.add("Hệ thống xét đơn nạp thành công đầu tiên trong ngày để cộng ưu đãi.");
        } else if (ruleType.contains("CUỐI TUẦN")) {
            vm.steps.add("Ưu đãi chỉ áp dụng cho giao dịch hợp lệ vào thứ Bảy và Chủ nhật theo thời gian máy chủ.");
        } else {
            vm.steps.add("Hệ thống tự đối soát điều kiện sau khi đơn nạp thành công.");
        }

        vm.steps.add("Theo dõi thưởng tại lịch sử ví, hộp thư hoặc khu Nhận thưởng của Trung Tâm Của Tôi.");
    }

    private void fillNotes(PromotionDetailVm vm) {
        vm.notes.add("Mỗi khuyến mãi có giới hạn nhận theo từng tài khoản. Hệ thống sẽ chặn cộng trùng theo mã đơn nạp.");
        vm.notes.add("Khuyến mãi chỉ áp dụng với đơn nạp thành công. Đơn chờ thanh toán hoặc bị hủy sẽ không được tính.");
        vm.notes.add("Tiền thưởng có thể phát sinh yêu cầu cược trước khi rút, tùy theo rule của từng chương trình.");
        vm.notes.add("Nếu không đủ điều kiện nhận, bạn có thể tạo ticket hỗ trợ để admin kiểm tra lịch sử nạp và khuyến mãi.");
    }

    private PromotionRuleEntity firstRuleOf(Long promotionId) {
        List<PromotionRuleEntity> rules = promotionRuleRepository.findByPromotion_IdOrderByIdAsc(promotionId);
        return rules == null || rules.isEmpty() ? null : rules.get(0);
    }

    private String normalizeAsset(String path, String code) {
        if (path == null || path.isBlank() || "noimage.png".equalsIgnoreCase(path.trim())) {
            return fallbackPromoAsset(code);
        }

        String clean = path.trim().replace("\\", "/");

        if (clean.startsWith("http://") || clean.startsWith("https://") || clean.startsWith("/")) {
            return clean;
        }

        if (clean.startsWith("uploads/")) {
            return "/" + clean;
        }

        if (clean.startsWith("client/img/")) {
            return "/" + clean;
        }

        if (clean.startsWith("promo/")) {
            return "/client/img/" + clean;
        }

        return "/client/img/promo/" + clean;
    }

    private String normalizeMissionAsset(String path, String code) {
        if (path == null || path.isBlank() || "noimage.png".equalsIgnoreCase(path.trim())) {
            return fallbackMissionAsset(code);
        }

        String clean = path.trim().replace("\\", "/");

        if (clean.startsWith("http://") || clean.startsWith("https://") || clean.startsWith("/")) {
            return clean;
        }

        if (clean.startsWith("uploads/")) {
            return "/" + clean;
        }

        if (clean.startsWith("client/img/")) {
            return "/" + clean;
        }

        if (clean.startsWith("promo/")) {
            return "/client/img/" + clean;
        }

        return "/client/img/promo/" + clean;
    }

    private String fallbackPromoAsset(String code) {
        String c = code == null ? "" : code.toUpperCase(Locale.ROOT);

        if (c.contains("WEEKEND")) {
            return "/client/img/promo/promo-weekend6888.svg";
        }

        if (c.contains("VIP")) {
            return "/client/img/promo/promo-vip18888.svg";
        }

        if (c.contains("DAILY")) {
            return "/client/img/promo/promo-daily1888.svg";
        }

        return "/client/img/promo/promo-nd100.svg";
    }

    private String fallbackMissionAsset(String code) {
        String c = code == null ? "" : code.toUpperCase(Locale.ROOT);

        if (c.contains("WEEKLY")) {
            return "/client/img/promo/promo-weekend6888.svg";
        }

        if (c.contains("MONTHLY")) {
            return "/client/img/promo/promo-vip18888.svg";
        }

        return "/client/img/promo/promo-daily1888.svg";
    }

    private boolean isActiveNow(PromotionEntity promotion) {
        Boolean active = promotion.getIsActive();
        LocalDateTime now = LocalDateTime.now();

        return Boolean.TRUE.equals(active)
                && promotion.getStartAt() != null
                && promotion.getEndAt() != null
                && !promotion.getStartAt().isAfter(now)
                && !promotion.getEndAt().isBefore(now);
    }

    private String timeText(LocalDateTime startAt, LocalDateTime endAt) {
        if (startAt == null && endAt == null) {
            return "Không giới hạn thời gian";
        }

        if (startAt == null) {
            return "Đến " + endAt.format(VI_DATE_TIME);
        }

        if (endAt == null) {
            return "Từ " + startAt.format(VI_DATE_TIME);
        }

        return startAt.format(VI_DATE_TIME) + " - " + endAt.format(VI_DATE_TIME);
    }

    private String badgeFor(PromotionRuleEntity rule) {
        if (rule == null || rule.getRuleType() == null) {
            return "HOT";
        }

        return switch (rule.getRuleType()) {
            case "FIRST_DEPOSIT" -> "Nạp đầu";
            case "DAILY_FIRST_DEPOSIT", "DAILY_RELOAD_DEPOSIT" -> "Mỗi ngày";
            case "RELOAD_DEPOSIT" -> "Nạp lại";
            case "WEEKEND_DEPOSIT" -> "Cuối tuần";
            case "DEPOSIT_AMOUNT" -> "Nạp lớn";
            default -> "Ưu đãi";
        };
    }

    private String accentClass(PromotionRuleEntity rule) {
        if (rule == null || rule.getRuleType() == null) {
            return "is-green";
        }

        return switch (rule.getRuleType()) {
            case "FIRST_DEPOSIT" -> "is-gold";
            case "DAILY_FIRST_DEPOSIT", "DAILY_RELOAD_DEPOSIT", "RELOAD_DEPOSIT" -> "is-green";
            case "WEEKEND_DEPOSIT" -> "is-red";
            case "DEPOSIT_AMOUNT" -> "is-purple";
            default -> "is-green";
        };
    }

    private String rewardText(PromotionRuleEntity rule) {
        if (rule == null) {
            return "Ưu đãi đang mở";
        }

        long bonusPercent = readLong(rule.getParamsJson(), "bonusPercent", 0L);
        long maxBonusChip = readLong(rule.getParamsJson(), "maxBonusChip", 0L);
        if (bonusPercent > 0) {
            String text = "Thưởng thêm " + bonusPercent + "% CHIP";
            return maxBonusChip > 0 ? text + " • tối đa " + formatNumber(maxBonusChip) + " CHIP" : text;
        }

        long bonusChip = readLong(rule.getParamsJson(), "bonusChip", 0L);
        if (bonusChip <= 0) {
            return "Ưu đãi đang mở";
        }

        return "Thưởng thêm " + formatNumber(bonusChip) + " CHIP";
    }

    private String conditionText(PromotionRuleEntity rule) {
        if (rule == null) {
            return "Điều kiện xem chi tiết tại trang khuyến mãi.";
        }

        long minAmount = readLong(rule.getParamsJson(), "minAmount", 0L);
        String amount = minAmount > 0 ? "Nạp từ " + formatNumber(minAmount) + "đ" : "Có điều kiện riêng";

        return switch (rule.getRuleType()) {
            case "FIRST_DEPOSIT" -> amount + " • chỉ áp dụng lần nạp đầu tiên của tài khoản";
            case "DAILY_FIRST_DEPOSIT" -> amount + " • áp dụng đơn nạp đầu tiên trong ngày";
            case "RELOAD_DEPOSIT" -> amount + " • tài khoản phải từng nạp thành công";
            case "DAILY_RELOAD_DEPOSIT" -> amount + " • nạp lại, đơn đầu tiên trong ngày";
            case "WEEKEND_DEPOSIT" -> amount + " • áp dụng vào thứ Bảy, Chủ nhật";
            case "DEPOSIT_AMOUNT" -> amount + " • áp dụng khi đạt mốc nạp yêu cầu";
            default -> amount;
        };
    }

    private String wageringStatusLabel(String status) {
        if (status == null) {
            return "Đang cược";
        }

        return switch (status.toUpperCase(Locale.ROOT)) {
            case "COMPLETED" -> "Đã đủ cược";
            case "NOT_REQUIRED" -> "Không yêu cầu cược";
            case "PENDING_WAGER" -> "Đang cược";
            case "LOCKED" -> "Đang khóa cược";
            case "EXPIRED" -> "Hết hạn";
            default -> status;
        };
    }

    private String wageringStatusClass(String status) {
        if (status == null) {
            return "is-pending";
        }

        return switch (status.toUpperCase(Locale.ROOT)) {
            case "COMPLETED", "NOT_REQUIRED" -> "is-completed";
            case "EXPIRED" -> "is-expired";
            case "LOCKED" -> "is-locked";
            default -> "is-pending";
        };
    }

    private String missionPeriodLabel(String period) {
        if (period == null) {
            return "Ngày";
        }

        return switch (period.toUpperCase(Locale.ROOT)) {
            case "DAILY" -> "Ngày";
            case "WEEKLY" -> "Tuần";
            case "MONTHLY" -> "Tháng";
            default -> period;
        };
    }

    private String missionTargetLabel(String json, String type, Long target) {
        String description = readText(json, "description", "");

        if (description != null && !description.isBlank()) {
            return description;
        }

        String t = type == null ? "" : type.toUpperCase(Locale.ROOT);

        return switch (t) {
            case "BET_COUNT" -> "Đặt cược " + formatNumber(target) + " ván";
            case "WIN_COUNT" -> "Thắng " + formatNumber(target) + " ván";
            case "BET_AMOUNT" -> "Cược tổng cộng " + formatNumber(target) + " CHIP";
            case "LOGIN" -> "Đăng nhập trong kỳ nhiệm vụ";
            case "LEADERBOARD_RANK" -> leaderboardTargetText(json);
            default -> "Hoàn thành điều kiện nhiệm vụ";
        };
    }

    private String leaderboardTargetText(String json) {
        String scope = readText(json, "scope", "");
        long rankFrom = readLong(json, "rankFrom", 0L);
        long rankTo = readLong(json, "rankTo", 0L);

        String scopeText = switch (scope.toUpperCase(Locale.ROOT)) {
            case "DAILY" -> "BXH ngày";
            case "WEEKLY" -> "BXH tuần";
            case "MONTHLY" -> "BXH tháng";
            default -> "BXH";
        };

        if (rankFrom > 0 && rankTo > 0 && rankFrom != rankTo) {
            return "Đạt hạng " + rankFrom + "-" + rankTo + " " + scopeText;
        }

        if (rankTo > 0) {
            return "Đạt hạng Top " + rankTo + " " + scopeText;
        }

        return "Đạt thứ hạng yêu cầu trên " + scopeText;
    }

    private Long missionCurrentValue(String progressJson, String type) {
        String t = type == null ? "" : type.toUpperCase(Locale.ROOT);

        if ("LEADERBOARD_RANK".equals(t)) {
            return readLong(progressJson, "rank", 0L);
        }

        long current = readLong(progressJson, "current", 0L);

        if (current <= 0) {
            current = readLong(progressJson, "score", 0L);
        }

        return current;
    }

    private String missionProgressText(String progressJson, String type, Long current, Long target) {
        String t = type == null ? "" : type.toUpperCase(Locale.ROOT);

        if ("LEADERBOARD_RANK".equals(t)) {
            long rank = readLong(progressJson, "rank", 0L);
            long score = readLong(progressJson, "score", 0L);

            if (rank > 0) {
                return "Hạng " + rank + " • Điểm " + formatNumber(score);
            }

            return "Chưa có thứ hạng";
        }

        if ("BET_AMOUNT".equals(t)) {
            return formatNumber(current) + " / " + formatNumber(target) + " CHIP";
        }

        if ("LOGIN".equals(t)) {
            return current > 0 ? "Đã đăng nhập" : "Chưa ghi nhận đăng nhập";
        }

        return formatNumber(current) + " / " + formatNumber(target);
    }

    private String missionStatusLabel(String status) {
        if (status == null) {
            return "Đang làm";
        }

        return switch (status.toUpperCase(Locale.ROOT)) {
            case "COMPLETED" -> "Hoàn thành";
            case "CLAIMED" -> "Đã nhận";
            case "IN_PROGRESS" -> "Đang làm";
            case "NOT_STARTED" -> "Chưa bắt đầu";
            case "EXPIRED" -> "Hết hạn";
            default -> status;
        };
    }

    private String missionStatusClass(String status) {
        if (status == null) {
            return "is-progress";
        }

        return switch (status.toUpperCase(Locale.ROOT)) {
            case "COMPLETED" -> "is-completed";
            case "CLAIMED" -> "is-claimed";
            case "EXPIRED" -> "is-expired";
            case "NOT_STARTED" -> "is-not-started";
            default -> "is-progress";
        };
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

    private String readText(String json, String field, String fallback) {
        if (json == null || json.isBlank()) {
            return fallback;
        }

        try {
            JsonNode root = objectMapper.readTree(json);

            if (!root.has(field) || root.get(field).isNull()) {
                return fallback;
            }

            return root.get(field).asText(fallback);
        } catch (Exception ex) {
            return fallback;
        }
    }

    private String resolveGameName(Long gameId) {
        if (gameId == null) {
            return "game đã nhận hoàn trả";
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

    private Long safeLong(Long value) {
        return value == null ? 0L : value;
    }

    private String safeText(String value, String fallback) {
        if (value == null || value.trim().isEmpty()) {
            return fallback;
        }

        return value.trim();
    }

    private String abbreviate(String value, int max) {
        String text = safeText(value, "");

        if (text.length() <= max) {
            return text;
        }

        return text.substring(0, Math.max(0, max - 3)) + "...";
    }

    private String formatNumber(long value) {
        return String.format(Locale.US, "%,d", value).replace(',', '.');
    }

    private void fillRuleExplain(PromotionDetailVm vm,
                                 PromotionEntity promotion,
                                 PromotionRuleEntity rule,
                                 Long userId) {
        PromotionDetailVm.PromotionRuleExplainVm ex = new PromotionDetailVm.PromotionRuleExplainVm();

        if (rule == null) {
            ex.ruleType = "UNKNOWN";
            ex.ruleTypeLabel = "Chưa cấu hình rule";
            ex.eligible = false;
            ex.notEligibleReasons.add("Khuyến mãi này chưa có rule áp dụng trong bảng promo.promotion_rules.");
            ex.tips.add("Vui lòng liên hệ hỗ trợ hoặc admin để kiểm tra cấu hình khuyến mãi.");
            vm.ruleExplain = ex;
            return;
        }

        ex.ruleType = safeText(rule.getRuleType(), "UNKNOWN");
        ex.ruleTypeLabel = ruleTypeLabel(ex.ruleType);
        ex.minAmount = readLong(rule.getParamsJson(), "minAmount", 0L);
        ex.bonusChip = readLong(rule.getParamsJson(), "bonusChip", 0L);
        long bonusPercent = readLong(rule.getParamsJson(), "bonusPercent", 0L);
        long maxBonusChip = readLong(rule.getParamsJson(), "maxBonusChip", 0L);
        ex.maxClaimsPerUser = rule.getMaxClaimsPerUser();
        ex.userClaimedCount = 0L;
        ex.eligible = true;

        ex.conditions.add("Loại khuyến mãi: " + ex.ruleTypeLabel);

        if (ex.minAmount != null && ex.minAmount > 0) {
            ex.conditions.add("Số tiền nạp tối thiểu: " + formatNumber(ex.minAmount) + "đ.");
        } else {
            ex.conditions.add("Không yêu cầu số tiền nạp tối thiểu trong params_json.");
        }

        if (bonusPercent > 0) {
            String percentText = "Thưởng " + bonusPercent + "% trên CHIP quy đổi gốc";
            if (maxBonusChip > 0) {
                percentText += ", tối đa " + formatNumber(maxBonusChip) + " CHIP";
            }
            ex.conditions.add(percentText + ".");
        } else if (ex.bonusChip != null && ex.bonusChip > 0) {
            ex.conditions.add("Thưởng dự kiến: " + formatNumber(ex.bonusChip) + " CHIP.");
        } else {
            ex.conditions.add("Rule chưa cấu hình mức thưởng hợp lệ.");
        }

        if (ex.maxClaimsPerUser != null && ex.maxClaimsPerUser > 0) {
            ex.conditions.add("Giới hạn mỗi tài khoản: " + ex.maxClaimsPerUser + " lần nhận.");
        } else {
            ex.conditions.add("Không giới hạn số lần nhận theo max_claims_per_user.");
        }

        addRuleSpecificConditions(ex);

        LocalDateTime now = LocalDateTime.now();

        if (!Boolean.TRUE.equals(promotion.getIsActive())) {
            ex.eligible = false;
            ex.notEligibleReasons.add("Khuyến mãi đang tắt vì is_active = 0.");
        }

        if (promotion.getStartAt() != null && promotion.getStartAt().isAfter(now)) {
            ex.eligible = false;
            ex.notEligibleReasons.add("Khuyến mãi chưa bắt đầu. Thời gian bắt đầu: "
                    + promotion.getStartAt().format(VI_DATE_TIME) + ".");
        }

        if (promotion.getEndAt() != null && promotion.getEndAt().isBefore(now)) {
            ex.eligible = false;
            ex.notEligibleReasons.add("Khuyến mãi đã hết hạn. Thời gian kết thúc: "
                    + promotion.getEndAt().format(VI_DATE_TIME) + ".");
        }

        if (userId != null && userId > 0) {
            long claimedCount = promotionClaimRepository.countByPromotion_IdAndUser_Id(promotion.getId(), userId);
            ex.userClaimedCount = claimedCount;

            if (ex.maxClaimsPerUser != null && ex.maxClaimsPerUser > 0 && claimedCount >= ex.maxClaimsPerUser) {
                ex.eligible = false;
                ex.notEligibleReasons.add("Bạn đã nhận khuyến mãi này " + claimedCount
                        + " lần, đạt giới hạn " + ex.maxClaimsPerUser + " lần.");
            }
        } else {
            ex.tips.add("Bạn cần đăng nhập để hệ thống kiểm tra số lần đã nhận của tài khoản.");
        }

        addRuleSpecificTips(ex);

        if (ex.notEligibleReasons.isEmpty()) {
            ex.notEligibleReasons.add("Hiện chưa phát hiện lý do chặn trực tiếp. Bạn vẫn cần tạo đơn nạp đúng điều kiện để hệ thống cộng thưởng.");
        }

        vm.ruleExplain = ex;
    }

    private void addRuleSpecificConditions(PromotionDetailVm.PromotionRuleExplainVm ex) {
        String type = ex.ruleType == null ? "" : ex.ruleType.toUpperCase(Locale.ROOT);

        switch (type) {
            case "FIRST_DEPOSIT" -> {
                ex.conditions.add("Chỉ áp dụng cho lần nạp đầu tiên của tài khoản.");
                ex.conditions.add("Nếu tài khoản đã từng nạp thành công trước đó thì không đủ điều kiện nhận.");
            }
            case "DAILY_FIRST_DEPOSIT" -> {
                ex.conditions.add("Chỉ áp dụng cho đơn nạp đầu tiên trong ngày.");
                ex.conditions.add("Nếu hôm nay đã có một đơn nạp thành công trước đó thì đơn sau không được tính.");
            }
            case "RELOAD_DEPOSIT" -> ex.conditions.add("Tài khoản phải có ít nhất một đơn nạp thành công trước đó.");
            case "DAILY_RELOAD_DEPOSIT" -> {
                ex.conditions.add("Tài khoản phải có lịch sử nạp thành công trước đó.");
                ex.conditions.add("Chỉ áp dụng cho đơn nạp thành công đầu tiên trong ngày.");
            }
            case "WEEKEND_DEPOSIT" -> {
                ex.conditions.add("Chỉ áp dụng cho giao dịch hợp lệ vào thứ Bảy hoặc Chủ nhật.");
                ex.conditions.add("Nếu nạp từ thứ Hai đến thứ Sáu thì không đủ điều kiện nhận.");
            }
            case "DEPOSIT_AMOUNT" -> ex.conditions.add("Áp dụng khi số tiền nạp đạt mốc yêu cầu trong params_json.");
            default -> ex.conditions.add("Rule chưa có diễn giải riêng. Hệ thống vẫn đọc minAmount, bonusChip và max_claims_per_user.");
        }
    }

    private void addRuleSpecificTips(PromotionDetailVm.PromotionRuleExplainVm ex) {
        String type = ex.ruleType == null ? "" : ex.ruleType.toUpperCase(Locale.ROOT);

        switch (type) {
            case "FIRST_DEPOSIT" -> ex.tips.add("Muốn nhận ưu đãi này, tài khoản phải chưa từng có đơn nạp thành công nào trước đó.");
            case "DAILY_FIRST_DEPOSIT" -> ex.tips.add("Nên chọn promo này cho đơn nạp đầu tiên trong ngày để tránh bị chặn.");
            case "RELOAD_DEPOSIT" -> ex.tips.add("Ưu đãi này không áp dụng cho tài khoản chưa từng nạp.");
            case "DAILY_RELOAD_DEPOSIT" -> ex.tips.add("Mỗi ngày chỉ nên dùng cho đơn nạp lại đầu tiên.");
            case "WEEKEND_DEPOSIT" -> ex.tips.add("Chỉ nên chọn promo này vào thứ Bảy hoặc Chủ nhật.");
            case "DEPOSIT_AMOUNT" -> ex.tips.add("Hãy nhập số tiền nạp bằng hoặc lớn hơn số tiền tối thiểu.");
            default -> ex.tips.add("Đọc kỹ điều kiện trước khi tạo đơn nạp.");
        }

        if (ex.minAmount != null && ex.minAmount > 0) {
            ex.tips.add("Khi nạp tiền, nhập tối thiểu " + formatNumber(ex.minAmount) + "đ để đạt điều kiện minAmount.");
        }
    }

    private String ruleTypeLabel(String ruleType) {
        if (ruleType == null) {
            return "Không rõ";
        }

        return switch (ruleType.toUpperCase(Locale.ROOT)) {
            case "FIRST_DEPOSIT" -> "Nạp đầu tiên";
            case "DAILY_FIRST_DEPOSIT" -> "Nạp đầu tiên trong ngày";
            case "RELOAD_DEPOSIT" -> "Nạp lại";
            case "DAILY_RELOAD_DEPOSIT" -> "Nạp lại đầu tiên trong ngày";
            case "WEEKEND_DEPOSIT" -> "Nạp cuối tuần";
            case "DEPOSIT_AMOUNT" -> "Nạp theo mốc tiền";
            default -> ruleType;
        };
    }

    public static class PromotionClaimProgressPageVm {
        public long totalCount;
        public long completedCount;
        public long pendingCount;
        public long expiredCount;
        public List<PromotionClaimProgressVm> rows = new ArrayList<>();
    }

    public static class PromotionClaimProgressVm {
        public Long id;
        public Long promotionId;
        public String promotionCode;
        public String promotionName;
        public LocalDateTime claimAt;
        public LocalDateTime expiresAt;
        public String refType;
        public Long refId;
        public String scopeText;
        public Long grantedChip;
        public Long requiredWager;
        public Long currentWager;
        public Long remainingWager;
        public String wageringStatus;
        public String statusLabel;
        public String statusClass;
        public int progressPercent;
    }

    public static class MissionCenterPageVm {
        public long totalCount;
        public long dailyCount;
        public long weeklyCount;
        public long monthlyCount;
        public long completedCount;
        public long inProgressCount;
        public long claimedCount;
        public List<MissionCenterVm> rows = new ArrayList<>();
    }

    public static class MissionCenterVm {
        public Long id;
        public String code;
        public String name;
        public String thumbnailUrl;
        public String bannerUrl;
        public String period;
        public String periodLabel;
        public Long rewardChip;
        public String targetJson;
        public String targetType;
        public Long targetValue;
        public String targetLabel;
        public String description;
        public String progressJson;
        public Long currentValue;
        public String progressText;
        public String status;
        public String statusLabel;
        public String statusClass;
        public int progressPercent;
        public LocalDateTime updatedAt;
    }
}