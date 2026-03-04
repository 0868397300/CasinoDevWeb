package sopvn.demo.payment.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import sopvn.demo.payment.entity.PaymentGatewayConfigEntity;

@Repository
public interface PaymentGatewayConfigRepository extends JpaRepository<PaymentGatewayConfigEntity, Long> {
}