package sopvn.demo.payment.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import sopvn.demo.payment.entity.PayoutJobEntity;

public interface PayoutJobRepository extends JpaRepository<PayoutJobEntity, Long> {
	// Hàm này giúp Spring Boot tự động tìm kiếm PayoutJob dựa trên ID của WithdrawRequest
    Optional<PayoutJobEntity> findByWithdrawRequestId(Long withdrawRequestId);
	
}
