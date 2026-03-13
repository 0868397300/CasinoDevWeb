package sopvn.demo.promo.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.data.repository.query.Param;
import sopvn.demo.promo.entity.PromotionEntity;

import java.util.List;
import java.util.Optional;

@Repository
public interface PromotionRepository extends JpaRepository<PromotionEntity, Long> {

    @Query("""
        SELECT p
        FROM PromotionEntity p
        WHERE p.isActive = true
          AND p.startAt <= CURRENT_TIMESTAMP
          AND p.endAt >= CURRENT_TIMESTAMP
        ORDER BY p.startAt DESC, p.id DESC
    """)
    List<PromotionEntity> findActiveNow();

    Optional<PromotionEntity> findByCodeIgnoreCase(String code);

    @Query("""
        SELECT p
        FROM PromotionEntity p
        WHERE p.id = :promotionId
          AND p.isActive = true
          AND p.startAt <= CURRENT_TIMESTAMP
          AND p.endAt >= CURRENT_TIMESTAMP
    """)
    Optional<PromotionEntity> findActiveById(@Param("promotionId") Long promotionId);
}
