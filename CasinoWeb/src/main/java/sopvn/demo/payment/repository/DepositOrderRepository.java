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

    @Query("SELECT d FROM DepositOrderEntity d JOIN d.user u WHERE " +
           "(:keyword IS NULL OR :keyword = '' OR " +
           "LOWER(u.username) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(d.orderCode) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "AND (:status IS NULL OR :status = '' OR :status = 'ALL' OR d.status = :status)")
    Page<DepositOrderEntity> searchDeposits(@Param("keyword") String keyword, 
                                            @Param("status") String status, 
                                            Pageable pageable);

    Long countByStatus(String status);

    // Tính tổng tiền nạp thành công trong ngày hôm nay
    @Query(value = "SELECT SUM(amount) FROM payment.deposit_orders WHERE status = 'SUCCESS' AND CAST(completed_at AS DATE) = CAST(GETDATE() AS DATE)", nativeQuery = true)
    BigDecimal sumTotalDepositToday(); 

    Optional<DepositOrderEntity> findByOrderCode(String orderCode);
    // Lưu ý: Câu query SQL Server trên dùng GETDATE(). Nếu bạn dùng MySQL thì đổi thành CURDATE().
}