package sopvn.demo.promo.viewmodel;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class PromotionDetailVm {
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

    public LocalDateTime startAt;
    public LocalDateTime endAt;

    public String heroTitle;
    public String heroSubtitle;
    public String stepsTitle;

    public List<String> steps = new ArrayList<>();
    public List<String> notes = new ArrayList<>();

    public PromotionRuleExplainVm ruleExplain = new PromotionRuleExplainVm();

    public static class PromotionRuleExplainVm {
        public String ruleType;
        public String ruleTypeLabel;
        public Long minAmount;
        public Long bonusChip;
        public Integer maxClaimsPerUser;
        public Long userClaimedCount;

        public boolean eligible;
        public List<String> conditions = new ArrayList<>();
        public List<String> notEligibleReasons = new ArrayList<>();
        public List<String> tips = new ArrayList<>();
    }
}