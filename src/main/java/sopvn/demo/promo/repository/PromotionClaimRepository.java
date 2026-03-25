package sopvn.demo.promo.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import sopvn.demo.promo.entity.PromotionClaimEntity;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

@Repository
public interface PromotionClaimRepository extends JpaRepository<PromotionClaimEntity, Long> {

    long countByPromotion_IdAndUser_Id(Long promotionId, Long userId);

    boolean existsByPromotion_IdAndUser_IdAndRefTypeAndRefId(Long promotionId, Long userId, String refType, Long refId);

    /**
     * Admin: tìm kiếm claims với pagination.
     * JOIN FETCH c.user và c.promotion để tránh LazyInitializationException khi Thymeleaf render.
     * countQuery riêng (không FETCH) để SQL COUNT chạy nhẹ — quan trọng khi table có hàng triệu rows.
     * Index IX_promotion_claims_user (user_id) đã có sẵn trong DB → query filter theo user nhanh.
     */
    @Query(value = "SELECT c FROM PromotionClaimEntity c JOIN FETCH c.user u JOIN FETCH c.promotion p WHERE " +
                   "(:keyword IS NULL OR :keyword = '' OR LOWER(u.username) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
                   "AND (:promotionId IS NULL OR c.promotion.id = :promotionId) " +
                   "AND (:wageringStatus IS NULL OR :wageringStatus = '' OR c.wageringStatus = :wageringStatus)",
           countQuery = "SELECT COUNT(c) FROM PromotionClaimEntity c JOIN c.user u WHERE " +
                        "(:keyword IS NULL OR :keyword = '' OR LOWER(u.username) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
                        "AND (:promotionId IS NULL OR c.promotion.id = :promotionId) " +
                        "AND (:wageringStatus IS NULL OR :wageringStatus = '' OR c.wageringStatus = :wageringStatus)")
    Page<PromotionClaimEntity> searchClaims(@Param("keyword") String keyword,
                                             @Param("promotionId") Long promotionId,
                                             @Param("wageringStatus") String wageringStatus,
                                             Pageable pageable);

    // Tổng chip đã phát hôm nay — native query để tận dụng DB index trên claim_at
    @Query(value = "SELECT ISNULL(SUM(granted_chip), 0) FROM promo.promotion_claims WHERE CAST(claim_at AS DATE) = CAST(GETDATE() AS DATE)", nativeQuery = true)
    Long sumChipGrantedToday();

    // Đếm claims hôm nay
    @Query(value = "SELECT COUNT(1) FROM promo.promotion_claims WHERE CAST(claim_at AS DATE) = CAST(GETDATE() AS DATE)", nativeQuery = true)
    Long countClaimsToday();

    // Đếm wagering đang pending (chưa hoàn thành)
    @Query("SELECT COUNT(c) FROM PromotionClaimEntity c WHERE c.wageringStatus = 'LOCKED'")
    Long countPendingWagering();

    // Kiểm tra trước khi xóa promotion — đếm claims LOCKED của 1 promotion cụ thể
    @Query("SELECT COUNT(c) FROM PromotionClaimEntity c WHERE c.promotion.id = :promoId AND c.wageringStatus = 'LOCKED'")
    long countLockedClaimsByPromotionId(@Param("promoId") Long promoId);

    // Xóa toàn bộ claims của 1 promotion (dùng khi admin xóa promotion)
    @Modifying
    @Query("DELETE FROM PromotionClaimEntity c WHERE c.promotion.id = :promoId")
    void deleteByPromotionId(@Param("promoId") Long promoId);

    List<PromotionClaimEntity> findByUser_IdAndWageringStatusInOrderByClaimAtAsc(Long userId, Collection<String> statuses);
}
