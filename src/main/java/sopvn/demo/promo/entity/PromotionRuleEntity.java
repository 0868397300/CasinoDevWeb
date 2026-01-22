package sopvn.demo.promo.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.ColumnDefault;

@Entity
@Table(name = "promotion_rules", schema = "promo")
@Data
public class PromotionRuleEntity {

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