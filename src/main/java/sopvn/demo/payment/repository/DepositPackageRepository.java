package sopvn.demo.payment.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import sopvn.demo.payment.entity.DepositPackageEntity;

import java.util.List;

@Repository
public interface DepositPackageRepository extends JpaRepository<DepositPackageEntity, Long> {
    List<DepositPackageEntity> findByIsActiveTrueOrderByPriceAmountAsc();
}
