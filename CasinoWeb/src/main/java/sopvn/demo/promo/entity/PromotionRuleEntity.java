package sopvn.demo.promo.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.ColumnDefault;

@Entity
@Table(name = "promotion_rules", schema = "promo")
@Data
public class PromotionRuleEntity {

    public PromotionRuleEntity() {
		super();
		// TODO Auto-generated constructor stub
	}

	public PromotionRuleEntity(Long id, PromotionEntity promotion, String ruleType, String paramsJson,
			Integer maxClaimsPerUser) {
		super();
		this.id = id;
		this.promotion = promotion;
		this.ruleType = ruleType;
		this.paramsJson = paramsJson;
		this.maxClaimsPerUser = maxClaimsPerUser;
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public PromotionEntity getPromotion() {
		return promotion;
	}

	public void setPromotion(PromotionEntity promotion) {
		this.promotion = promotion;
	}

	public String getRuleType() {
		return ruleType;
	}

	public void setRuleType(String ruleType) {
		this.ruleType = ruleType;
	}

	public String getParamsJson() {
		return paramsJson;
	}

	public void setParamsJson(String paramsJson) {
		this.paramsJson = paramsJson;
	}

	public Integer getMaxClaimsPerUser() {
		return maxClaimsPerUser;
	}

	public void setMaxClaimsPerUser(Integer maxClaimsPerUser) {
		this.maxClaimsPerUser = maxClaimsPerUser;
	}

	@Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "promotion_id", nullable = false)
    private PromotionEntity promotion;

    @Column(name = "rule_type", nullable = false, length = 30)
    private String ruleType;

    @Column(name = "params_json", nullable = false, columnDefinition = "nvarchar(max)")
    private String paramsJson;

    @Column(name = "max_claims_per_user", nullable = false)
    @ColumnDefault("1")
    private Integer maxClaimsPerUser;
}