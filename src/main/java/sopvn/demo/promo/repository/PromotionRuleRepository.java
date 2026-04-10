package sopvn.demo.promo.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import sopvn.demo.promo.entity.PromotionRuleEntity;

import java.util.List;

@Repository
public interface PromotionRuleRepository extends JpaRepository<PromotionRuleEntity, Long> {
    List<PromotionRuleEntity> findByPromotion_IdOrderByIdAsc(Long promotionId);

    // Xóa toàn bộ rules của 1 promotion (dùng khi admin xóa promotion)
    @Modifying
    @Query("DELETE FROM PromotionRuleEntity r WHERE r.promotion.id = :promoId")
    void deleteByPromotionId(@Param("promoId") Long promoId);
}