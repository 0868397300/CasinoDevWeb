package sopvn.demo.payment.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import sopvn.demo.payment.entity.DepositOrderEntity;

import jakarta.persistence.LockModeType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface DepositOrderRepository extends JpaRepository<DepositOrderEntity, Long> {

    /**
     * JOIN FETCH các quan hệ được hiển thị trên dashboard để tránh lỗi lazy load.
     * countQuery tách riêng vì Spring Data không thể tự tạo COUNT từ FETCH JOIN.
     */
    @Query(value = "SELECT d FROM DepositOrderEntity d " +
                   "JOIN FETCH d.user u " +
                   "LEFT JOIN FETCH d.depositPackage dp " +
                   "LEFT JOIN FETCH d.selectedPromotion sp " +
                   "WHERE (:keyword IS NULL OR :keyword = '' OR " +
                   "LOWER(u.username) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
                   "LOWER(d.orderCode) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
                   "CAST(d.id AS string) LIKE CONCAT('%', :keyword, '%')) " +
                   "AND (:status IS NULL OR :status = '' OR :status = 'ALL' OR d.status = :status) " +
                   "AND (:packageId IS NULL OR dp.id = :packageId) " +
                   "AND (:promotionId IS NULL OR sp.id = :promotionId)",
           countQuery = "SELECT COUNT(d) FROM DepositOrderEntity d " +
                        "LEFT JOIN d.depositPackage dp " +
                        "LEFT JOIN d.selectedPromotion sp " +
                        "JOIN d.user u " +
                        "WHERE (:keyword IS NULL OR :keyword = '' OR " +
                        "LOWER(u.username) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
                        "LOWER(d.orderCode) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
                        "CAST(d.id AS string) LIKE CONCAT('%', :keyword, '%')) " +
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

    @Query("SELECT COALESCE(SUM(d.amount), 0) FROM DepositOrderEntity d WHERE d.status = 'SUCCESS'")
    BigDecimal sumTotalDepositAmount();

    @Query("SELECT COALESCE(SUM(d.amount), 0) FROM DepositOrderEntity d WHERE d.status = :status AND d.completedAt BETWEEN :start AND :end")
    BigDecimal sumAmountByStatusAndCompletedAtBetween(@Param("status") String status, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT d FROM DepositOrderEntity d JOIN FETCH d.user u ORDER BY d.createdAt DESC")
    List<DepositOrderEntity> findTop5Deposits(Pageable pageable);

    boolean existsByDepositPackage_Id(Long packageId);

    Optional<DepositOrderEntity> findByOrderCode(String orderCode);

    @Query("""
            SELECT d
            FROM DepositOrderEntity d
            JOIN FETCH d.user u
            LEFT JOIN FETCH d.depositPackage dp
            LEFT JOIN FETCH d.selectedPromotion sp
            WHERE d.orderCode = :orderCode
            """)
    Optional<DepositOrderEntity> findDetailedByOrderCode(@Param("orderCode") String orderCode);

    /**
     * Khóa đơn trong lúc xử lý callback RETURN/IPN. Nếu VNPAY gửi RETURN và IPN
     * gần như đồng thời thì chỉ một transaction được phép chốt trạng thái/cộng CHIP.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT d
            FROM DepositOrderEntity d
            JOIN FETCH d.user u
            LEFT JOIN FETCH d.depositPackage dp
            LEFT JOIN FETCH d.selectedPromotion sp
            WHERE d.orderCode = :orderCode
            """)
    Optional<DepositOrderEntity> findDetailedByOrderCodeForUpdate(@Param("orderCode") String orderCode);

    /**
     * Khóa đơn theo ID cho thao tác đối soát thủ công của admin. Admin và callback
     * VNPAY cùng khóa đúng một dòng deposit_orders nên không thể cộng CHIP song song.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT d
            FROM DepositOrderEntity d
            JOIN FETCH d.user u
            LEFT JOIN FETCH d.depositPackage dp
            LEFT JOIN FETCH d.selectedPromotion sp
            WHERE d.id = :id
            """)
    Optional<DepositOrderEntity> findDetailedByIdForUpdate(@Param("id") Long id);


    /**
     * Tìm đơn PENDING cùng nội dung còn hiệu lực để tái sử dụng thay vì tạo bản ghi trùng.
     * User row đã được khóa PESSIMISTIC_WRITE ở service trước khi chạy truy vấn này.
     */
    @Query("""
            SELECT d
            FROM DepositOrderEntity d
            LEFT JOIN FETCH d.depositPackage dp
            LEFT JOIN FETCH d.selectedPromotion sp
            WHERE d.user.id = :userId
              AND d.status = 'PENDING'
              AND d.createdAt >= :cutoff
              AND d.amount = :amount
              AND ((:packageId IS NULL AND d.depositPackage IS NULL) OR dp.id = :packageId)
              AND ((:promotionId IS NULL AND d.selectedPromotion IS NULL) OR sp.id = :promotionId)
            ORDER BY d.createdAt DESC, d.id DESC
            """)
    List<DepositOrderEntity> findReusablePendingOrder(@Param("userId") Long userId,
                                                       @Param("packageId") Long packageId,
                                                       @Param("promotionId") Long promotionId,
                                                       @Param("amount") BigDecimal amount,
                                                       @Param("cutoff") LocalDateTime cutoff,
                                                       Pageable pageable);

    @Query("""
            SELECT DISTINCT d
            FROM DepositOrderEntity d
            LEFT JOIN FETCH d.depositPackage dp
            LEFT JOIN FETCH d.selectedPromotion sp
            WHERE d.user.id = :userId
            ORDER BY d.createdAt DESC, d.id DESC
            """)
    List<DepositOrderEntity> findRecentByUserId(@Param("userId") Long userId, Pageable pageable);


    @Query("""
            SELECT d
            FROM DepositOrderEntity d
            LEFT JOIN FETCH d.depositPackage dp
            LEFT JOIN FETCH d.selectedPromotion sp
            WHERE d.user.id = :userId
              AND d.status = 'PENDING'
              AND d.createdAt >= :cutoff
            ORDER BY d.createdAt DESC, d.id DESC
            """)
    List<DepositOrderEntity> findActivePendingOrders(@Param("userId") Long userId,
                                                      @Param("cutoff") LocalDateTime cutoff);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT d
            FROM DepositOrderEntity d
            LEFT JOIN FETCH d.depositPackage dp
            LEFT JOIN FETCH d.selectedPromotion sp
            WHERE d.user.id = :userId
              AND d.orderCode = :orderCode
            """)
    Optional<DepositOrderEntity> findDetailedByUserIdAndOrderCodeForUpdate(
            @Param("userId") Long userId,
            @Param("orderCode") String orderCode);

    @Query("""
            SELECT d
            FROM DepositOrderEntity d
            LEFT JOIN FETCH d.depositPackage dp
            LEFT JOIN FETCH d.selectedPromotion sp
            WHERE d.user.id = :userId AND d.orderCode = :orderCode
            """)
    Optional<DepositOrderEntity> findDetailedByUserIdAndOrderCode(@Param("userId") Long userId,
                                                                  @Param("orderCode") String orderCode);

    /**
     * Lịch sử nạp của một người chơi, nạp luôn gói và khuyến mãi đã chọn để render chi tiết.
     */
    @Query("""
            SELECT DISTINCT d
            FROM DepositOrderEntity d
            LEFT JOIN FETCH d.depositPackage dp
            LEFT JOIN FETCH d.selectedPromotion sp
            WHERE d.user.id = :userId
            ORDER BY d.createdAt DESC, d.id DESC
            """)
    List<DepositOrderEntity> findHistoryByUserId(@Param("userId") Long userId);

    /**
     * Lịch sử nạp mobile có phân trang và lọc trạng thái. SUCCESS/COMPLETED
     * được hiển thị ngoài app dưới tên COMPLETED; các trạng thái lỗi/hủy/hết hạn giữ riêng.
     */
    @Query(value = """
            SELECT d
            FROM DepositOrderEntity d
            LEFT JOIN FETCH d.depositPackage dp
            LEFT JOIN FETCH d.selectedPromotion sp
            WHERE d.user.id = :userId
              AND d.status IN :statuses
            ORDER BY d.createdAt DESC, d.id DESC
            """,
            countQuery = """
            SELECT COUNT(d)
            FROM DepositOrderEntity d
            WHERE d.user.id = :userId
              AND d.status IN :statuses
            """)
    Page<DepositOrderEntity> findHistoryPageByUserIdAndStatuses(
            @Param("userId") Long userId,
            @Param("statuses") List<String> statuses,
            Pageable pageable
    );


    @Query(value = """
            SELECT d
            FROM DepositOrderEntity d
            LEFT JOIN FETCH d.depositPackage dp
            LEFT JOIN FETCH d.selectedPromotion sp
            WHERE d.user.id = :userId
              AND d.status IN :statuses
              AND (:fromAt IS NULL OR d.createdAt >= :fromAt)
              AND (:toAt IS NULL OR d.createdAt < :toAt)
            ORDER BY d.createdAt DESC, d.id DESC
            """,
            countQuery = """
            SELECT COUNT(d)
            FROM DepositOrderEntity d
            WHERE d.user.id = :userId
              AND d.status IN :statuses
              AND (:fromAt IS NULL OR d.createdAt >= :fromAt)
              AND (:toAt IS NULL OR d.createdAt < :toAt)
            """)
    Page<DepositOrderEntity> findHistoryPageByUserIdAndStatusesAndCreatedAt(
            @Param("userId") Long userId,
            @Param("statuses") List<String> statuses,
            @Param("fromAt") LocalDateTime fromAt,
            @Param("toAt") LocalDateTime toAt,
            Pageable pageable
    );

    /**
     * Khóa các đơn PENDING quá hạn trước khi chuyển trạng thái để tránh scheduler và
     * callback VNPAY cùng xử lý một đơn tại cùng thời điểm.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT d
            FROM DepositOrderEntity d
            WHERE d.status = 'PENDING'
              AND d.createdAt < :cutoff
              AND (:userId IS NULL OR d.user.id = :userId)
            ORDER BY d.createdAt ASC, d.id ASC
            """)
    List<DepositOrderEntity> findStalePendingOrdersForUpdate(@Param("userId") Long userId,
                                                             @Param("cutoff") LocalDateTime cutoff);

    /**
     * Bulk update giữ lại để dùng cho tác vụ bảo trì SQL nếu cần; luồng ứng dụng dùng
     * findStalePendingOrdersForUpdate để còn ghi được payment.deposit_events.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE DepositOrderEntity d
               SET d.status = 'EXPIRED',
                   d.completedAt = :expiredAt
             WHERE d.status = 'PENDING'
               AND d.createdAt < :cutoff
               AND (:userId IS NULL OR d.user.id = :userId)
            """)
    int expireStalePendingOrders(@Param("userId") Long userId,
                                 @Param("cutoff") LocalDateTime cutoff,
                                 @Param("expiredAt") LocalDateTime expiredAt);

    @Query("""
            SELECT COALESCE(SUM(d.amount), 0)
            FROM DepositOrderEntity d
            WHERE d.user.id = :userId
              AND d.status = 'SUCCESS'
            """)
    BigDecimal getTotalDepositoryByUserId(@Param("userId") Long userId);
}
