package sopvn.demo.payment.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import sopvn.demo.payment.entity.PayoutJobEntity;

public interface PayoutJobRepository extends JpaRepository<PayoutJobEntity, Long> {

}
