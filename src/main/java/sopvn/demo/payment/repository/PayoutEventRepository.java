package sopvn.demo.payment.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import sopvn.demo.payment.entity.PayoutEventEntity;

import java.util.List;

@Repository
public interface PayoutEventRepository extends JpaRepository<PayoutEventEntity, Long> {
    List<PayoutEventEntity> findByPayoutJobIdOrderByCreatedAtDesc(Long payoutJobId);
}
