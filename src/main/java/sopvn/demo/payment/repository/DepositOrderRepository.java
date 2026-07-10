package sopvn.demo.payment.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import sopvn.demo.payment.entity.DepositOrderEntity;
import java.math.BigDecimal;
import java.util.Optional;

@Repository
public interface DepositOrderRepository extends JpaRepository<DepositOrderEntity, Long> {

    /**
     * FIX: JOIN FETCH d.user để load user trong cùng 1 query.
     * Nếu dùng JOIN thường, user bị lazy → LazyInitializationException khi Thymeleaf
     * render order.user.username sau khi Hibernate session đã đóng.
     *
     * countQuery riêng là BẮT BUỘC khi dùng JOIN FETCH với Page —
     * Spring Data không thể tự tạo COUNT query từ FETCH join.
     */
    @Query(value = "SELECT d FROM DepositOrderEntity d " +
                   "JOIN FETCH d.user u " +
                   "LEFT JOIN FETCH d.depositPackage dp " +
                   "LEFT JOIN FETCH d.selectedPromotion sp " +
                   "WHERE (:keyword IS NULL OR :keyword = '' OR " +
                   "LOWER(u.username) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
                   "LOWER(d.orderCode) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
                   "AND (:status IS NULL OR :status = '' OR :status = 'ALL' OR d.status = :status) " +
                   "AND (:packageId IS NULL OR dp.id = :packageId) " +
                   "AND (:promotionId IS NULL OR sp.id = :promotionId)",
           countQuery = "SELECT COUNT(d) FROM DepositOrderEntity d " +
                        "LEFT JOIN d.depositPackage dp " +
                        "LEFT JOIN d.selectedPromotion sp " +
                        "JOIN d.user u " +
                        "WHERE (:keyword IS NULL OR :keyword = '' OR " +
                        "LOWER(u.username) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
                        "LOWER(d.orderCode) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
                        "AND (:status IS NULL OR :status = '' OR :status = 'ALL' OR d.status = :status) " +
                        "AND (:packageId IS NULL OR dp.id = :packageId) " +
                        "AND (:promotionId IS NULL OR sp.id = :promotionId)")
    Page<DepositOrderEntity> searchDeposits(@Param("keyword") String keyword,
                                            @Param("status") String status,
                                            @Param("packageId") Long packageId,
                                            @Param("promotionId") Long promotionId,
                                            Pageable pageable);

    Long countByStatus(String status);

    @Query(value = "SELECT SUM(amount) FROM payment.deposit_orders WHERE status = 'SUCCESS' AND CAST(completed_at AS DATE) = CAST(GETDATE() AS DATE)", nativeQuery = true)
    BigDecimal sumTotalDepositToday();

    boolean existsByDepositPackage_Id(Long packageId);

    Optional<DepositOrderEntity> findByOrderCode(String orderCode);
    java.util.List<DepositOrderEntity> findAllByUser_IdOrderByCreatedAtDesc(Long userId);
    
    
    
    
    
    
    
    
    @Query("""
			select coalesce(sum(d.amount), 0)
			from DepositOrderEntity d 
			where d.user.id = :userId
			and d.status = 'SUCCESS'
		
			""")
		BigDecimal getTotalDepositoryByUserId(@Param("userId") Long userId) ; 
    
    
    
    
    
    
}
