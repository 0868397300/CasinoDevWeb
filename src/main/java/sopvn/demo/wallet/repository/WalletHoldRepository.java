package sopvn.demo.wallet.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import sopvn.demo.wallet.entity.WalletHoldEntity;

import java.util.List;

@Repository
public interface WalletHoldRepository extends JpaRepository<WalletHoldEntity, Long> {
    // Tìm các khoản hold của 1 ví, sắp xếp mới nhất lên đầu
    List<WalletHoldEntity> findByWalletIdOrderByCreatedAtDesc(Long walletId);
}