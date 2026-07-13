package sopvn.demo.promo.viewmodel;

import java.time.LocalDateTime;

public class PromotionCardVm {
    public Long id;
    public String code;
    public String name;

    public String thumbnailUrl;
    public String bannerUrl;
    public String description;
    public String shortDescription;

    public String badge;
    public String rewardText;
    public String conditionText;
    public String accentClass;
    public String timeText;

    public boolean activeNow;

    // Metadata used by the deposit page to preview and validate a promotion.
    public String ruleType;
    public long minAmount;
    public long bonusChip;
    public long bonusPercent;
    public long maxBonusChip;
    public boolean availableForUser = true;
    public String availabilityText = "Có thể chọn";

    public LocalDateTime startAt;
    public LocalDateTime endAt;
}
