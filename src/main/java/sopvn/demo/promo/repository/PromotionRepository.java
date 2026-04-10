package sopvn.demo.promo.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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
        SELECT p FROM PromotionEntity p
        WHERE p.isActive = true
          AND p.startAt <= CURRENT_TIMESTAMP
          AND p.endAt >= CURRENT_TIMESTAMP
        ORDER BY p.startAt DESC, p.id DESC
    """)
    List<PromotionEntity> findActiveNow();

    Optional<PromotionEntity> findByCodeIgnoreCase(String code);
    boolean existsByCodeIgnoreCase(String code);

    // FIX: Check tên trùng — khi tạo/sửa thông báo lỗi rõ ràng
    boolean existsByNameIgnoreCase(String name);

    @Query("SELECT COUNT(p) > 0 FROM PromotionEntity p WHERE LOWER(p.name) = LOWER(:name) AND p.id <> :excludeId")
    boolean existsByNameIgnoreCaseAndIdNot(@Param("name") String name, @Param("excludeId") Long excludeId);

    @Query("""
        SELECT p FROM PromotionEntity p
        WHERE p.id = :promotionId
          AND p.isActive = true
          AND p.startAt <= CURRENT_TIMESTAMP
          AND p.endAt >= CURRENT_TIMESTAMP
    """)
    Optional<PromotionEntity> findActiveById(@Param("promotionId") Long promotionId);

    @Query(value = "SELECT p FROM PromotionEntity p WHERE " +
                   "(:keyword IS NULL OR :keyword = '' OR " +
                   "LOWER(p.name) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
                   "LOWER(p.code) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
                   "AND (:isActive IS NULL OR p.isActive = :isActive)",
           countQuery = "SELECT COUNT(p) FROM PromotionEntity p WHERE " +
                        "(:keyword IS NULL OR :keyword = '' OR " +
                        "LOWER(p.name) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
                        "LOWER(p.code) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
                        "AND (:isActive IS NULL OR p.isActive = :isActive)")
    Page<PromotionEntity> searchPromotions(@Param("keyword") String keyword,
                                           @Param("isActive") Boolean isActive,
                                           Pageable pageable);

    Long countByIsActive(boolean isActive);

    @Query("SELECT COUNT(p) FROM PromotionEntity p WHERE p.isActive = true AND p.startAt <= CURRENT_TIMESTAMP AND p.endAt >= CURRENT_TIMESTAMP")
    Long countCurrentlyRunning();
}