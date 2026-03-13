package sopvn.demo.wallet.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import sopvn.demo.wallet.entity.BalanceSnapshotEntity;

import java.time.LocalDate;
import java.util.Optional;

@Repository
public interface WalletBalanceSnapshotRepository extends JpaRepository<BalanceSnapshotEntity, Long> {
    // Kiểm tra xem ví này đã được chốt sổ ngày hôm nay chưa
    boolean existsByWalletIdAndAsOfDate(Long walletId, LocalDate asOfDate);
    
 // 2. [THÊM MỚI] Tìm danh sách snapshot theo ngày cụ thể (Dùng cho bộ lọc)
    Page<BalanceSnapshotEntity> findByAsOfDate(LocalDate asOfDate, Pageable pageable);
    
 // [THÊM MỚI] Tìm 1 snapshot cụ thể của 1 ví vào 1 ngày (Để cập nhật số dư)
    Optional<BalanceSnapshotEntity> findByWalletIdAndAsOfDate(Long walletId, LocalDate asOfDate);

}