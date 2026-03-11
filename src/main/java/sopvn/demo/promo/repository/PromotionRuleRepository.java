package sopvn.demo.promo.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import sopvn.demo.promo.entity.PromotionRuleEntity;

import java.util.List;

@Repository
public interface PromotionRuleRepository extends JpaRepository<PromotionRuleEntity, Long> {
    List<PromotionRuleEntity> findByPromotion_IdOrderByIdAsc(Long promotionId);
}
