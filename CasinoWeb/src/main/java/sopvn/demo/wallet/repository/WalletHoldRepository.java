package sopvn.demo.wallet.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import sopvn.demo.wallet.entity.WalletHoldEntity;

import java.util.List;

@Repository
public interface WalletHoldRepository extends JpaRepository<WalletHoldEntity, Long> {
    // Tìm các khoản hold của 1 ví, sắp xếp mới nhất lên đầu
    List<WalletHoldEntity> findByWalletIdOrderByCreatedAtDesc(Long walletId);
    
 // [THÊM MỚI] Tìm kiếm khoản Hold theo Username/Email và Trạng thái
    @Query("SELECT h FROM WalletHoldEntity h JOIN h.wallet w JOIN w.user u WHERE " +
           "(:keyword IS NULL OR :keyword = '' OR " +
           "LOWER(u.username) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(u.email) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "AND (:status IS NULL OR :status = '' OR h.status = :status)")
    Page<WalletHoldEntity> searchHolds(@Param("keyword") String keyword, 
                                       @Param("status") String status, 
                                       Pageable pageable);
    
 // [THÊM MỚI] Tính tổng tiền của tất cả các khoản đang giữ (Status = HELD)
    @Query("SELECT SUM(h.amount) FROM WalletHoldEntity h WHERE h.status = 'HELD'")
    Long sumTotalActiveHolds();
    
 // Thêm vào WalletHoldRepository.java của bạn
    java.util.Optional<WalletHoldEntity> findByRefTypeAndRefId(String refType, Long refId);
}