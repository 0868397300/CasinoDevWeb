package sopvn.demo.wallet.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import sopvn.demo.wallet.entity.WalletLedgerEntryEntity;

import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional(isolation = Isolation.READ_UNCOMMITTED, readOnly = true)
public interface WalletLedgerEntryRepository extends JpaRepository<WalletLedgerEntryEntity, Long> {

    @Query("SELECT COALESCE(SUM(CASE WHEN le.direction = 'CREDIT' THEN le.amount ELSE -le.amount END), 0) FROM WalletLedgerEntryEntity le WHERE le.wallet.id = :walletId")
    Long sumAmountByWalletId(@Param("walletId") Long walletId);

    /** Ledger net tại đúng thời điểm snapshot. */
    @Query("SELECT COALESCE(SUM(CASE WHEN le.direction = 'CREDIT' THEN le.amount ELSE -le.amount END), 0) " +
           "FROM WalletLedgerEntryEntity le WHERE le.wallet.id = :walletId AND le.createdAt < :cutoff")
    Long sumAmountByWalletIdBefore(@Param("walletId") Long walletId,
                                   @Param("cutoff") java.time.LocalDateTime cutoff);

    // Tìm lịch sử giao dịch của một ví cụ thể (để hiển thị chi tiết ví)
    // Sắp xếp mặc định: Mới nhất lên đầu
    Page<WalletLedgerEntryEntity> findByWalletIdOrderByCreatedAtDesc(Long walletId, Pageable pageable);

    @Query(value = "SELECT le FROM WalletLedgerEntryEntity le JOIN FETCH le.wallet w JOIN FETCH w.user u WHERE w.id = :walletId",
           countQuery = "SELECT COUNT(le) FROM WalletLedgerEntryEntity le WHERE le.wallet.id = :walletId")
    Page<WalletLedgerEntryEntity> findByWalletId(@Param("walletId") Long walletId, Pageable pageable);

    boolean existsByIdempotencyKey(String idempotencyKey);

    /**
     * Guard theo nghiệp vụ: một đơn nạp chỉ được có một bút toán CREDIT gốc,
     * kể cả callback VNPAY và thao tác đối soát admin dùng idempotency key khác nhau.
     */
    boolean existsByTypeAndDirectionAndRefTypeAndRefId(String type,
                                                       String direction,
                                                       String refType,
                                                       Long refId);

    @Query(value = "SELECT le FROM WalletLedgerEntryEntity le JOIN FETCH le.wallet w JOIN FETCH w.user u " +
           "WHERE (:keyword IS NULL OR :keyword = '' " +
           "   OR UPPER(u.username) LIKE UPPER(CONCAT('%', :keyword, '%')) " +
           "   OR UPPER(u.email) LIKE UPPER(CONCAT('%', :keyword, '%')) " +
           "   OR UPPER(le.idempotencyKey) LIKE UPPER(CONCAT('%', :keyword, '%')) " +
           "   OR UPPER(le.refType) LIKE UPPER(CONCAT('%', :keyword, '%')) " +
           "   OR CAST(le.id AS string) LIKE CONCAT('%', :keyword, '%') " +
           "   OR CAST(le.refId AS string) LIKE CONCAT('%', :keyword, '%')) " +
           "AND (:type IS NULL OR :type = '' OR le.type = :type) " +
           "AND (:direction IS NULL OR :direction = '' OR le.direction = :direction) " +
           "AND le.createdAt >= :startDate " +
           "AND le.createdAt <= :endDate",
           countQuery = "SELECT COUNT(le) FROM WalletLedgerEntryEntity le JOIN le.wallet w JOIN w.user u " +
           "WHERE (:keyword IS NULL OR :keyword = '' " +
           "   OR UPPER(u.username) LIKE UPPER(CONCAT('%', :keyword, '%')) " +
           "   OR UPPER(u.email) LIKE UPPER(CONCAT('%', :keyword, '%')) " +
           "   OR UPPER(le.idempotencyKey) LIKE UPPER(CONCAT('%', :keyword, '%')) " +
           "   OR UPPER(le.refType) LIKE UPPER(CONCAT('%', :keyword, '%')) " +
           "   OR CAST(le.id AS string) LIKE CONCAT('%', :keyword, '%') " +
           "   OR CAST(le.refId AS string) LIKE CONCAT('%', :keyword, '%')) " +
           "AND (:type IS NULL OR :type = '' OR le.type = :type) " +
           "AND (:direction IS NULL OR :direction = '' OR le.direction = :direction) " +
           "AND le.createdAt >= :startDate " +
           "AND le.createdAt <= :endDate")
    Page<WalletLedgerEntryEntity> searchLedger(
            @org.springframework.data.repository.query.Param("keyword") String keyword,
            @org.springframework.data.repository.query.Param("type") String type,
            @org.springframework.data.repository.query.Param("direction") String direction,
            @org.springframework.data.repository.query.Param("startDate") java.time.LocalDateTime startDate,
            @org.springframework.data.repository.query.Param("endDate") java.time.LocalDateTime endDate,
            Pageable pageable);
}