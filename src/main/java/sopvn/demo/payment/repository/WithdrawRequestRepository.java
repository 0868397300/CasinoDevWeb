package sopvn.demo.payment.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import sopvn.demo.payment.entity.WithdrawRequestEntity;

@Repository
public interface WithdrawRequestRepository extends JpaRepository<WithdrawRequestEntity, Long> {

    /**
     * FIX: JOIN FETCH w.user để load user trong cùng 1 query.
     * Template withdraw đọc req.user.username và req.user.id —
     * nếu lazy sẽ crash sau khi session đóng.
     *
     * countQuery riêng là BẮT BUỘC khi dùng JOIN FETCH với Page.
     */
    @Query(value = "SELECT w FROM WithdrawRequestEntity w JOIN FETCH w.user u WHERE " +
                   "(:keyword IS NULL OR :keyword = '' OR LOWER(u.username) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
                   "CAST(w.id AS string) LIKE CONCAT('%', :keyword, '%') OR " +
                   "LOWER(COALESCE(w.bankAccountNo, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
                   "AND (:status IS NULL OR :status = '' OR :status = 'ALL' OR w.status = :status)",
           countQuery = "SELECT COUNT(w) FROM WithdrawRequestEntity w JOIN w.user u WHERE " +
                        "(:keyword IS NULL OR :keyword = '' OR LOWER(u.username) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
                        "CAST(w.id AS string) LIKE CONCAT('%', :keyword, '%') OR " +
                        "LOWER(COALESCE(w.bankAccountNo, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
                        "AND (:status IS NULL OR :status = '' OR :status = 'ALL' OR w.status = :status)")
    Page<WithdrawRequestEntity> searchWithdraws(@Param("keyword") String keyword,
                                                @Param("status") String status,
                                                Pageable pageable);

    Long countByStatus(String status);
    java.util.List<WithdrawRequestEntity> findAllByUser_IdOrderByCreatedAtDesc(Long userId);
    
    
    
    // tính tổng rút của 1 cá nhân 
    
    @Query ("""
    		select coalesce(sum(wt.amountChip), 0)
    		from WithdrawRequestEntity wt
    		where wt.user.id = :userId
    		and wt.status = 'PAID'		
    		""")
    	Long getTotalWithdrawByUserId(@Param("userId") Long userId) ; 
    
    
    
    
}
