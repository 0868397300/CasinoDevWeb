package sopvn.demo.payment.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import sopvn.demo.payment.entity.PayoutJobEntity;

public interface PayoutJobRepository extends JpaRepository<PayoutJobEntity, Long> {
	// Hàm này giúp Spring Boot tự động tìm kiếm PayoutJob dựa trên ID của WithdrawRequest
    Optional<PayoutJobEntity> findByWithdrawRequestId(Long withdrawRequestId);

    @Query("SELECT j FROM PayoutJobEntity j JOIN FETCH j.withdrawRequest r JOIN FETCH r.user u " +
           "WHERE (:keyword IS NULL OR :keyword = '' " +
           "   OR UPPER(u.username) LIKE UPPER(CONCAT('%', :keyword, '%')) " +
           "   OR UPPER(u.email) LIKE UPPER(CONCAT('%', :keyword, '%')) " +
           "   OR UPPER(r.bankAccountNo) LIKE UPPER(CONCAT('%', :keyword, '%')) " +
           "   OR UPPER(r.bankAccountName) LIKE UPPER(CONCAT('%', :keyword, '%'))) " +
           "AND (:status IS NULL OR :status = '' OR j.status = :status)")
    Page<PayoutJobEntity> searchPayoutJobs(
            @Param("keyword") String keyword,
            @Param("status") String status,
            Pageable pageable);
}
