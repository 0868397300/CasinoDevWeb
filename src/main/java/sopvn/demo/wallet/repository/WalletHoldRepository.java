package sopvn.demo.wallet.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import sopvn.demo.wallet.entity.WalletHoldEntity;

import java.util.List;
import java.util.Optional;

@Repository
public interface WalletHoldRepository extends JpaRepository<WalletHoldEntity, Long> {

    // Tìm các khoản hold của 1 ví — dùng trong wallet-detail (session còn mở trong service)
    List<WalletHoldEntity> findByWalletIdOrderByCreatedAtDesc(Long walletId);

    /**
     * FIX: JOIN FETCH h.wallet w JOIN FETCH w.user để load cả 2 cấp trong 1 query.
     * Template wallet-holds đọc hold.wallet.user.username —
     * chuỗi lazy 2 cấp (hold→wallet→user) → crash nếu không FETCH cả 2.
     *
     * countQuery riêng là BẮT BUỘC khi dùng JOIN FETCH với Page.
     */
    @Query(value = "SELECT h FROM WalletHoldEntity h JOIN FETCH h.wallet w JOIN FETCH w.user u WHERE " +
                   "(:keyword IS NULL OR :keyword = '' OR " +
                   "LOWER(u.username) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
                   "LOWER(u.email) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
                   "LOWER(h.holdType) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
                   "LOWER(h.refType) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
                   "CAST(h.id AS string) LIKE CONCAT('%', :keyword, '%') OR " +
                   "CAST(h.refId AS string) LIKE CONCAT('%', :keyword, '%')) " +
                   "AND (:status IS NULL OR :status = '' OR h.status = :status) " +
                   "AND (:holdType IS NULL OR :holdType = '' OR h.holdType = :holdType OR (LOWER(:holdType) LIKE 'withdraw%' AND LOWER(h.holdType) LIKE 'withdraw%')) " +
                   "AND (:refType IS NULL OR :refType = '' OR h.refType = :refType)",
           countQuery = "SELECT COUNT(h) FROM WalletHoldEntity h JOIN h.wallet w JOIN w.user u WHERE " +
                        "(:keyword IS NULL OR :keyword = '' OR " +
                        "LOWER(u.username) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
                        "LOWER(u.email) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
                        "LOWER(h.holdType) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
                        "LOWER(h.refType) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
                        "CAST(h.id AS string) LIKE CONCAT('%', :keyword, '%') OR " +
                        "CAST(h.refId AS string) LIKE CONCAT('%', :keyword, '%')) " +
                        "AND (:status IS NULL OR :status = '' OR h.status = :status) " +
                        "AND (:holdType IS NULL OR :holdType = '' OR h.holdType = :holdType OR (LOWER(:holdType) LIKE 'withdraw%' AND LOWER(h.holdType) LIKE 'withdraw%')) " +
                        "AND (:refType IS NULL OR :refType = '' OR h.refType = :refType)")
    Page<WalletHoldEntity> searchHolds(@Param("keyword") String keyword,
                                       @Param("status") String status,
                                       @Param("holdType") String holdType,
                                       @Param("refType") String refType,
                                       Pageable pageable);

    @Query("SELECT SUM(h.amount) FROM WalletHoldEntity h WHERE h.status = 'HELD'")
    Long sumTotalActiveHolds();

    /**
     * Tổng tiền hold còn hiệu lực tại một mốc thời gian. Không chỉ nhìn status hiện tại,
     * vì đối soát snapshot lịch sử phải dựa trên created_at/released_at của thời điểm đó.
     */
    @Query("SELECT COALESCE(SUM(h.amount), 0) FROM WalletHoldEntity h " +
           "WHERE h.wallet.id = :walletId AND h.createdAt < :cutoff " +
           "AND (h.releasedAt IS NULL OR h.releasedAt >= :cutoff)")
    Long sumActiveHoldAmountAt(@Param("walletId") Long walletId,
                               @Param("cutoff") java.time.LocalDateTime cutoff);

    Optional<WalletHoldEntity> findByRefTypeAndRefId(String refType, Long refId);
}