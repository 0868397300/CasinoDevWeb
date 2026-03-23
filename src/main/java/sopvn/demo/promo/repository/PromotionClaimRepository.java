package sopvn.demo.promo.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import sopvn.demo.promo.entity.PromotionClaimEntity;

import java.util.Collection;
import java.util.List;

@Repository
public interface PromotionClaimRepository extends JpaRepository<PromotionClaimEntity, Long> {
    long countByPromotion_IdAndUser_Id(Long promotionId, Long userId);

    boolean existsByPromotion_IdAndUser_IdAndRefTypeAndRefId(Long promotionId, Long userId, String refType, Long refId);

    List<PromotionClaimEntity> findByUser_IdAndWageringStatusInOrderByClaimAtAsc(Long userId, Collection<String> statuses);
}
