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

    public LocalDateTime startAt;
    public LocalDateTime endAt;
}