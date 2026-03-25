package sopvn.demo.promo.dto;

/**
 * DTO trả về từ REST endpoint /rules-data.
 * Không dùng entity trực tiếp vì Jackson sẽ serialize lazy field `promotion`
 * → gây infinite recursion hoặc LazyInitializationException.
 */
public class PromotionRuleDto {
    private Long id;
    private String ruleType;
    private String paramsJson;
    private int maxClaimsPerUser;

    public PromotionRuleDto() {}

    public PromotionRuleDto(Long id, String ruleType, String paramsJson, int maxClaimsPerUser) {
        this.id = id;
        this.ruleType = ruleType;
        this.paramsJson = paramsJson;
        this.maxClaimsPerUser = maxClaimsPerUser;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getRuleType() { return ruleType; }
    public void setRuleType(String ruleType) { this.ruleType = ruleType; }
    public String getParamsJson() { return paramsJson; }
    public void setParamsJson(String paramsJson) { this.paramsJson = paramsJson; }
    public int getMaxClaimsPerUser() { return maxClaimsPerUser; }
    public void setMaxClaimsPerUser(int maxClaimsPerUser) { this.maxClaimsPerUser = maxClaimsPerUser; }
}