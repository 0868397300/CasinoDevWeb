package sopvn.demo.promo.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sopvn.demo.payment.entity.DepositPackageEntity;
import sopvn.demo.payment.repository.DepositPackageRepository;
import sopvn.demo.promo.entity.PromotionEntity;
import sopvn.demo.promo.entity.PromotionRuleEntity;
import sopvn.demo.promo.repository.PromotionRepository;
import sopvn.demo.promo.repository.PromotionRuleRepository;
import sopvn.demo.promo.viewmodel.PromotionCardVm;
import sopvn.demo.promo.viewmodel.PromotionDetailVm;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

@Service
public class PromotionPageService {

    private final PromotionRepository promotionRepository;
    private final PromotionRuleRepository promotionRuleRepository;
    private final DepositPackageRepository depositPackageRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public PromotionPageService(PromotionRepository promotionRepository,
                                PromotionRuleRepository promotionRuleRepository,
                                DepositPackageRepository depositPackageRepository) {
        this.promotionRepository = promotionRepository;
        this.promotionRuleRepository = promotionRuleRepository;
        this.depositPackageRepository = depositPackageRepository;
    }

    @Transactional(readOnly = true)
    public List<PromotionCardVm> getActivePromotionCards() {
        List<PromotionEntity> promotions = promotionRepository.findActiveNow();
        List<PromotionCardVm> cards = new ArrayList<>();
        for (PromotionEntity promotion : promotions) {
            cards.add(toCard(promotion));
        }
        return cards;
    }

    @Transactional(readOnly = true)
    public PromotionDetailVm getPromotionDetail(String code) {
        PromotionEntity promotion = promotionRepository.findByCodeIgnoreCase(code)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy khuyến mãi: " + code));
        PromotionDetailVm vm = toDetail(promotion);
        fillSteps(vm);
        fillNotes(vm);
        return vm;
    }

    @Transactional(readOnly = true)
    public List<DepositPackageEntity> getActiveDepositPackages() {
        List<DepositPackageEntity> packages = depositPackageRepository.findByIsActiveTrueOrderByPriceAmountAsc();
        return packages == null ? Collections.emptyList() : packages;
    }

    private PromotionCardVm toCard(PromotionEntity promotion) {
        PromotionCardVm vm = new PromotionCardVm();
        vm.id = promotion.getId();
        vm.code = promotion.getCode();
        vm.name = promotion.getName();
        vm.thumbnailUrl = normalizeAsset(promotion.getThumbnailUrl());
        vm.bannerUrl = normalizeAsset(promotion.getBannerUrl());
        vm.description = promotion.getDescription();
        vm.startAt = promotion.getStartAt();
        vm.endAt = promotion.getEndAt();

        PromotionRuleEntity firstRule = firstRuleOf(promotion.getId());
        vm.badge = badgeFor(firstRule);
        vm.rewardText = rewardText(firstRule);
        vm.conditionText = conditionText(firstRule);
        vm.accentClass = accentClass(firstRule);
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
        vm.badge = base.badge;
        vm.rewardText = base.rewardText;
        vm.conditionText = base.conditionText;
        vm.accentClass = base.accentClass;
        vm.startAt = base.startAt;
        vm.endAt = base.endAt;
        vm.heroTitle = base.name;
        vm.heroSubtitle = base.rewardText != null ? base.rewardText : "Ưu đãi đang áp dụng";
        vm.stepsTitle = "Cách nhận ưu đãi";
        return vm;
    }

    private void fillSteps(PromotionDetailVm vm) {
        String ruleType = vm.badge == null ? "" : vm.badge.toUpperCase(Locale.ROOT);
        vm.steps.add("Đăng nhập tài khoản và vào khu vực nạp tiền.");
        vm.steps.add("Tạo đơn nạp hợp lệ theo đúng điều kiện của chương trình.");
        if (ruleType.contains("NẠP ĐẦU")) {
            vm.steps.add("Khi đơn nạp đầu tiên của tài khoản thành công, thưởng sẽ cộng tự động vào ví CHIP.");
        } else if (ruleType.contains("MỖI NGÀY")) {
            vm.steps.add("Chỉ đơn nạp thành công đầu tiên trong ngày mới nhận ưu đãi.");
        } else if (ruleType.contains("CUỐI TUẦN")) {
            vm.steps.add("Ưu đãi chỉ áp dụng cho thứ Bảy và Chủ nhật theo thời gian máy chủ.");
        } else {
            vm.steps.add("Ưu đãi được đối soát tự động sau khi đơn nạp thành công.");
        }
        vm.steps.add("Bạn có thể xem phần thưởng trong lịch sử ví và khu vực khuyến mãi.");
    }

    private void fillNotes(PromotionDetailVm vm) {
        vm.notes.add("Mỗi khuyến mãi có giới hạn nhận theo từng tài khoản. Hệ thống sẽ chặn cộng trùng theo mã đơn nạp.");
        vm.notes.add("Khuyến mãi chỉ áp dụng với đơn nạp thành công. Đơn chờ hoặc bị hủy sẽ không được tính.");
        vm.notes.add("Nếu một đơn nạp đồng thời thỏa nhiều ưu đãi, hệ thống có thể cộng nhiều thưởng nếu từng chương trình còn hiệu lực.");
    }

    private PromotionRuleEntity firstRuleOf(Long promotionId) {
        List<PromotionRuleEntity> rules = promotionRuleRepository.findByPromotion_IdOrderByIdAsc(promotionId);
        return (rules == null || rules.isEmpty()) ? null : rules.get(0);
    }

    private String normalizeAsset(String path) {
        if (path == null || path.isBlank()) return null;
        if (path.startsWith("http") || path.startsWith("/")) return path;
        return "/client/img/" + path;
    }

    private String badgeFor(PromotionRuleEntity rule) {
        if (rule == null || rule.getRuleType() == null) return "HOT";
        return switch (rule.getRuleType()) {
            case "FIRST_DEPOSIT" -> "Nạp đầu";
            case "DAILY_FIRST_DEPOSIT" -> "Mỗi ngày";
            case "WEEKEND_DEPOSIT" -> "Cuối tuần";
            case "DEPOSIT_AMOUNT" -> "Nạp lớn";
            default -> "Ưu đãi";
        };
    }

    private String accentClass(PromotionRuleEntity rule) {
        if (rule == null || rule.getRuleType() == null) return "is-green";
        return switch (rule.getRuleType()) {
            case "FIRST_DEPOSIT" -> "is-gold";
            case "DAILY_FIRST_DEPOSIT" -> "is-green";
            case "WEEKEND_DEPOSIT" -> "is-red";
            case "DEPOSIT_AMOUNT" -> "is-purple";
            default -> "is-green";
        };
    }

    private String rewardText(PromotionRuleEntity rule) {
        if (rule == null) return "Ưu đãi đang mở";
        long bonusChip = readLong(rule.getParamsJson(), "bonusChip", 0L);
        if (bonusChip <= 0) return "Ưu đãi đang mở";
        return "Thưởng thêm " + formatNumber(bonusChip) + " CHIP";
    }

    private String conditionText(PromotionRuleEntity rule) {
        if (rule == null) return "Điều kiện xem chi tiết tại trang khuyến mãi.";
        long minAmount = readLong(rule.getParamsJson(), "minAmount", 0L);
        String amount = minAmount > 0 ? ("Nạp từ " + formatNumber(minAmount) + "đ") : "Có điều kiện riêng";
        return switch (rule.getRuleType()) {
            case "FIRST_DEPOSIT" -> amount + " • áp dụng lần nạp đầu tiên của tài khoản";
            case "DAILY_FIRST_DEPOSIT" -> amount + " • áp dụng đơn nạp đầu tiên trong ngày";
            case "WEEKEND_DEPOSIT" -> amount + " • áp dụng vào thứ Bảy, Chủ nhật";
            case "DEPOSIT_AMOUNT" -> amount + " • áp dụng khi đạt mốc nạp yêu cầu";
            default -> amount;
        };
    }

    private long readLong(String json, String field, long fallback) {
        if (json == null || json.isBlank()) return fallback;
        try {
            JsonNode root = objectMapper.readTree(json);
            if (!root.has(field) || root.get(field).isNull()) return fallback;
            return root.get(field).asLong(fallback);
        } catch (Exception ex) {
            return fallback;
        }
    }

    private String formatNumber(long value) {
        return String.format(Locale.US, "%,d", value).replace(',', '.');
    }
}
