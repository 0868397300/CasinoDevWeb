package sopvn.demo.wallet.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import sopvn.demo.wallet.entity.WalletEntity;

@Repository
public interface WalletRepository extends JpaRepository<WalletEntity, Long> {

    // Tìm kiếm ví theo username hoặc email của user (Join bảng)
	@Query("SELECT w FROM WalletEntity w JOIN w.user u WHERE " +
	           "(:keyword IS NULL OR :keyword = '' OR " +
	           "LOWER(u.username) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
	           "LOWER(u.email) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
	           "AND (:status IS NULL OR :status = '' OR u.status = :status) " + 
	           "AND (:minBalance IS NULL OR w.availableBalance >= :minBalance) " +
	           "AND (:maxBalance IS NULL OR w.availableBalance <= :maxBalance) " +
	           "AND (:hasHeldBalance IS NULL OR :hasHeldBalance = FALSE OR w.heldBalance > 0)") 
	    Page<WalletEntity> searchWallets(@Param("keyword") String keyword, 
	                                     @Param("status") String status,
	                                     @Param("minBalance") Long minBalance,
	                                     @Param("maxBalance") Long maxBalance,
	                                     @Param("hasHeldBalance") Boolean hasHeldBalance,
	                                     Pageable pageable);
    
    @Query("SELECT SUM(w.availableBalance) FROM WalletEntity w")
    Long sumTotalAvailable();

    @Query("SELECT SUM(w.heldBalance) FROM WalletEntity w")
    Long sumTotalHeld();
    
    // [THÊM MỚI] Lấy ví dựa vào ID của user
    Optional<WalletEntity> findByUserId(Long userId);
}