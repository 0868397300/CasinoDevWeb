package sopvn.demo.promo.dto;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * DTO cho preview promotion ở admin — hiển thị đúng như client sẽ thấy.
 * Tính toán badge, accentClass, rewardText, conditionText từ rule đầu tiên.
 */
public class PromotionPreviewDto {
    private Long id;
    private String code;
    private String name;
    private String description;
    private String thumbnailUrl;
    private String bannerUrl;
    // Tính từ rule
    private String badge;
    private String accentClass;
    private String rewardText;
    private String conditionText;
    private String ruleType;
    private long minAmountVnd;  // ngưỡng nạp tối thiểu
    private long bonusChip;     // chip thưởng
    private int  maxClaimsPerUser;
    // Thời gian
    private String startAtFormatted;
    private String endAtFormatted;
    private boolean isActive;
    private boolean isExpired;
    private boolean isFuture;  // startAt chưa đến

    // Tỉ lệ quy đổi — 1 CHIP = 1.000 VND
    private static final long CHIP_RATE = 1_000L;
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public PromotionPreviewDto() {}

    public static PromotionPreviewDto build(
            Long id, String code, String name, String description,
            String thumbnailUrl, String bannerUrl,
            LocalDateTime startAt, LocalDateTime endAt, Boolean isActive,
            String ruleType, String paramsJson, int maxClaimsPerUser,
            long minAmountVnd, long bonusChip) {

        PromotionPreviewDto d = new PromotionPreviewDto();
        d.id = id; d.code = code; d.name = name; d.description = description;
        d.thumbnailUrl = thumbnailUrl; d.bannerUrl = bannerUrl;
        d.ruleType = ruleType; d.minAmountVnd = minAmountVnd;
        d.bonusChip = bonusChip; d.maxClaimsPerUser = maxClaimsPerUser;

        LocalDateTime now = LocalDateTime.now();
        d.isActive  = Boolean.TRUE.equals(isActive);
        d.isExpired = endAt != null && endAt.isBefore(now);
        d.isFuture  = startAt != null && startAt.isAfter(now);
        d.startAtFormatted = startAt != null ? startAt.format(FMT) : "";
        d.endAtFormatted   = endAt   != null ? endAt.format(FMT)   : "";

        // Badge & accent
        d.badge = switch (ruleType != null ? ruleType : "") {
            case "FIRST_DEPOSIT"       -> "Nạp đầu";
            case "DAILY_FIRST_DEPOSIT" -> "Mỗi ngày";
            case "WEEKEND_DEPOSIT"     -> "Cuối tuần";
            case "DEPOSIT_AMOUNT"      -> "Nạp lớn";
            default -> "HOT";
        };
        d.accentClass = switch (ruleType != null ? ruleType : "") {
            case "FIRST_DEPOSIT"       -> "is-gold";
            case "DAILY_FIRST_DEPOSIT" -> "is-green";
            case "WEEKEND_DEPOSIT"     -> "is-red";
            case "DEPOSIT_AMOUNT"      -> "is-purple";
            default -> "is-green";
        };

        // Reward & condition
        if (bonusChip > 0) {
            d.rewardText = String.format("Thưởng thêm %,d CHIP (= %,d đ)", bonusChip, bonusChip * CHIP_RATE)
                    .replace(',', '.');
        } else {
            d.rewardText = "Ưu đãi đang mở";
        }
        String amountStr = minAmountVnd > 0
                ? String.format("Nạp từ %,dđ (≈ %,d CHIP)", minAmountVnd, minAmountVnd / CHIP_RATE).replace(',', '.')
                : "Có điều kiện riêng";
        d.conditionText = switch (ruleType != null ? ruleType : "") {
            case "FIRST_DEPOSIT"       -> amountStr + " • áp dụng lần nạp đầu tiên";
            case "DAILY_FIRST_DEPOSIT" -> amountStr + " • áp dụng đơn nạp đầu tiên trong ngày";
            case "WEEKEND_DEPOSIT"     -> amountStr + " • áp dụng vào Thứ 7 & Chủ nhật";
            case "DEPOSIT_AMOUNT"      -> amountStr + " • áp dụng khi đạt mốc nạp yêu cầu";
            default -> amountStr;
        };
        return d;
    }

    // Getters
    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getThumbnailUrl() { return thumbnailUrl; }
    public String getBannerUrl() { return bannerUrl; }
    public String getBadge() { return badge; }
    public String getAccentClass() { return accentClass; }
    public String getRewardText() { return rewardText; }
    public String getConditionText() { return conditionText; }
    public String getRuleType() { return ruleType; }
    public long getMinAmountVnd() { return minAmountVnd; }
    public long getBonusChip() { return bonusChip; }
    public int getMaxClaimsPerUser() { return maxClaimsPerUser; }
    public String getStartAtFormatted() { return startAtFormatted; }
    public String getEndAtFormatted() { return endAtFormatted; }
    public boolean isActive() { return isActive; }
    public boolean isExpired() { return isExpired; }
    public boolean isFuture() { return isFuture; }
}