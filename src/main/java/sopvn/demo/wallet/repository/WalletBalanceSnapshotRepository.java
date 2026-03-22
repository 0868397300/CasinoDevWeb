package sopvn.demo.wallet.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import sopvn.demo.wallet.entity.BalanceSnapshotEntity;

import java.time.LocalDate;
import java.util.Optional;

@Repository
public interface WalletBalanceSnapshotRepository extends JpaRepository<BalanceSnapshotEntity, Long> {

    boolean existsByWalletIdAndAsOfDate(Long walletId, LocalDate asOfDate);

    Optional<BalanceSnapshotEntity> findByWalletIdAndAsOfDate(Long walletId, LocalDate asOfDate);

    /**
     * FIX: JOIN FETCH s.wallet và JOIN FETCH w.user để load cả 2 liên kết trong 1 query.
     * Template reconciliation đọc item.wallet.user.username —
     * chuỗi lazy 2 cấp (snapshot→wallet→user) → crash nếu không FETCH cả 2.
     *
     * countQuery riêng là BẮT BUỘC khi dùng JOIN FETCH với Page.
     */
    @Query(value = "SELECT s FROM BalanceSnapshotEntity s JOIN FETCH s.wallet w JOIN FETCH w.user u WHERE s.asOfDate = :date",
           countQuery = "SELECT COUNT(s) FROM BalanceSnapshotEntity s WHERE s.asOfDate = :date")
    Page<BalanceSnapshotEntity> findByAsOfDate(@Param("date") LocalDate asOfDate, Pageable pageable);

    /**
     * FIX: findAll(Pageable) mặc định cũng lazy — override bằng FETCH để tránh crash
     * khi render danh sách reconciliation không lọc theo ngày.
     *
     * countQuery riêng là BẮT BUỘC khi dùng JOIN FETCH với Page.
     */
    @Query(value = "SELECT s FROM BalanceSnapshotEntity s JOIN FETCH s.wallet w JOIN FETCH w.user u",
           countQuery = "SELECT COUNT(s) FROM BalanceSnapshotEntity s")
    Page<BalanceSnapshotEntity> findAllWithUser(Pageable pageable);
}