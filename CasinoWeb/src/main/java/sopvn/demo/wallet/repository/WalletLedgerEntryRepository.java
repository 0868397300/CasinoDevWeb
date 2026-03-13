package sopvn.demo.wallet.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import sopvn.demo.wallet.entity.WalletLedgerEntryEntity;

@Repository
public interface WalletLedgerEntryRepository extends JpaRepository<WalletLedgerEntryEntity, Long> {

    // Tìm lịch sử giao dịch của một ví cụ thể (để hiển thị chi tiết ví)
    // Sắp xếp mặc định: Mới nhất lên đầu
    Page<WalletLedgerEntryEntity> findByWalletIdOrderByCreatedAtDesc(Long walletId, Pageable pageable);

    boolean existsByIdempotencyKey(String idempotencyKey);
}