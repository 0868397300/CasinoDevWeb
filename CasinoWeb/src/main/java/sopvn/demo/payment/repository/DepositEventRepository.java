package sopvn.demo.payment.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import sopvn.demo.payment.entity.DepositEventEntity;

@Repository
public interface DepositEventRepository extends JpaRepository<DepositEventEntity, Long> {
}
