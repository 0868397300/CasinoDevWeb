package sopvn.demo.promo.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import sopvn.demo.promo.entity.PromotionClaimEntity;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

@Repository
public interface PromotionClaimRepository extends JpaRepository<PromotionClaimEntity, Long> {

    long countByPromotion_IdAndUser_Id(Long promotionId, Long userId);

    boolean existsByPromotion_IdAndUser_IdAndRefTypeAndRefId(Long promotionId,
                                                             Long userId,
                                                             String refType,
                                                             Long refId);

    @Query(value = """
            SELECT c FROM PromotionClaimEntity c
            JOIN FETCH c.user u
            JOIN FETCH c.promotion p
            WHERE (:keyword IS NULL OR :keyword = ''
                   OR LOWER(u.username) LIKE LOWER(CONCAT('%', :keyword, '%')))
              AND (:promotionId IS NULL OR c.promotion.id = :promotionId)
              AND (:wageringStatus IS NULL OR :wageringStatus = ''
                   OR c.wageringStatus = :wageringStatus)
            """,
            countQuery = """
            SELECT COUNT(c) FROM PromotionClaimEntity c
            JOIN c.user u
            WHERE (:keyword IS NULL OR :keyword = ''
                   OR LOWER(u.username) LIKE LOWER(CONCAT('%', :keyword, '%')))
              AND (:promotionId IS NULL OR c.promotion.id = :promotionId)
              AND (:wageringStatus IS NULL OR :wageringStatus = ''
                   OR c.wageringStatus = :wageringStatus)
            """)
    Page<PromotionClaimEntity> searchClaims(@Param("keyword") String keyword,
                                            @Param("promotionId") Long promotionId,
                                            @Param("wageringStatus") String wageringStatus,
                                            Pageable pageable);

    @Query("SELECT COALESCE(SUM(c.grantedChip), 0) FROM PromotionClaimEntity c")
    Long sumTotalChipGranted();

    @Query("SELECT COALESCE(SUM(c.grantedChip), 0) FROM PromotionClaimEntity c WHERE c.claimAt BETWEEN :start AND :end")
    Long sumGrantedChipByClaimAtBetween(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT c FROM PromotionClaimEntity c JOIN FETCH c.user u JOIN FETCH c.promotion p ORDER BY c.claimAt DESC")
    List<PromotionClaimEntity> findTop5Claims(Pageable pageable);

    @Query(value = """
            SELECT ISNULL(SUM(granted_chip), 0)
            FROM promo.promotion_claims
            WHERE CAST(claim_at AS DATE) = CAST(GETDATE() AS DATE)
            """, nativeQuery = true)
    Long sumChipGrantedToday();

    @Query(value = """
            SELECT COUNT(1)
            FROM promo.promotion_claims
            WHERE CAST(claim_at AS DATE) = CAST(GETDATE() AS DATE)
            """, nativeQuery = true)
    Long countClaimsToday();

    @Query("""
            SELECT COUNT(c)
            FROM PromotionClaimEntity c
            WHERE c.wageringStatus IN ('LOCKED', 'PENDING_WAGER')
            """)
    Long countPendingWagering();

    @Query("""
            SELECT COUNT(c)
            FROM PromotionClaimEntity c
            WHERE c.wageringStatus = 'NOT_REQUIRED'
            """)
    Long countNotRequired();

    @Query("""
            SELECT COUNT(c)
            FROM PromotionClaimEntity c
            WHERE c.promotion.id = :promoId
              AND c.wageringStatus IN ('LOCKED', 'PENDING_WAGER')
            """)
    long countLockedClaimsByPromotionId(@Param("promoId") Long promoId);

    @Modifying
    @Query("""
            DELETE FROM PromotionClaimEntity c
            WHERE c.promotion.id = :promoId
            """)
    void deleteByPromotionId(@Param("promoId") Long promoId);

    List<PromotionClaimEntity> findByUser_IdAndWageringStatusInOrderByClaimAtAsc(Long userId,
                                                                                  Collection<String> statuses);

    @Query("""
            SELECT c FROM PromotionClaimEntity c
            JOIN FETCH c.promotion p
            WHERE c.user.id = :userId
            ORDER BY c.claimAt DESC, c.id DESC
            """)
    List<PromotionClaimEntity> findProgressByUserId(@Param("userId") Long userId);
}