package sopvn.demo.wallet.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import jakarta.persistence.LockModeType;
import sopvn.demo.wallet.entity.WalletEntity;

@Repository
public interface WalletRepository extends JpaRepository<WalletEntity, Long> {

    /**
     * FIX: JOIN FETCH w.user để load user trong cùng 1 query.
     * AdminWalletService.mapToDto() đọc w.getUser().getUsername() —
     * nếu lazy sẽ crash "Could not initialize proxy UserEntity - no session".
     *
     * countQuery riêng là BẮT BUỘC khi dùng JOIN FETCH với Page.
     */
    @Query(value = "SELECT w FROM WalletEntity w JOIN FETCH w.user u WHERE " +
                   "(:keyword IS NULL OR :keyword = '' OR " +
                   "LOWER(u.username) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
                   "LOWER(u.email) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
                   "AND (:status IS NULL OR :status = '' OR u.status = :status) " +
                   "AND (:minBalance IS NULL OR w.availableBalance >= :minBalance) " +
                   "AND (:maxBalance IS NULL OR w.availableBalance <= :maxBalance) " +
                   "AND (:hasHeldBalance IS NULL OR :hasHeldBalance = FALSE OR w.heldBalance > 0)",
           countQuery = "SELECT COUNT(w) FROM WalletEntity w JOIN w.user u WHERE " +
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

    @Query("SELECT w FROM WalletEntity w JOIN FETCH w.user u ORDER BY w.availableBalance DESC")
    List<WalletEntity> findTop5Wallets(Pageable pageable);

    /**
     * FIX: JOIN FETCH user để mapToDto() có thể đọc w.getUser().* sau khi session đóng.
     * Dùng cho getWalletDetail() — không @Transactional nên cần FETCH trong query.
     */
    @Query("SELECT w FROM WalletEntity w JOIN FETCH w.user WHERE w.id = :id")
    Optional<WalletEntity> findByIdWithUser(@Param("id") Long id);

    /**
     * FIX: JOIN FETCH user để mapToDto() có thể đọc w.getUser().* sau khi session đóng.
     * Dùng cho getWalletByUserId() — không @Transactional nên cần FETCH trong query.
     */
    @Query("SELECT w FROM WalletEntity w JOIN FETCH w.user WHERE w.user.id = :userId")
    Optional<WalletEntity> findByUserIdWithUser(@Param("userId") Long userId);

    // Dùng nội bộ trong @Transactional methods (session còn mở, lazy OK)
    Optional<WalletEntity> findByUserId(Long userId);

    /**
     * Khóa dòng ví trong transaction tạo lệnh rút. Điều này ngăn hai request
     * đồng thời cùng vượt số dư hoặc vượt giới hạn lượt rút trong ngày.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT w FROM WalletEntity w WHERE w.user.id = :userId")
    Optional<WalletEntity> findByUserIdForUpdate(@Param("userId") Long userId);
    
 
    
    
    
    
}