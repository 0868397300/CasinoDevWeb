package sopvn.demo.payment.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import sopvn.demo.payment.entity.WithdrawRequestEntity;

@Repository
public interface WithdrawRequestRepository extends JpaRepository<WithdrawRequestEntity, Long> {

    @Query("SELECT w FROM WithdrawRequestEntity w JOIN w.user u WHERE " +
           "(:keyword IS NULL OR :keyword = '' OR LOWER(u.username) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "AND (:status IS NULL OR :status = '' OR :status = 'ALL' OR w.status = :status)")
    Page<WithdrawRequestEntity> searchWithdraws(@Param("keyword") String keyword, 
                                                @Param("status") String status, 
                                                Pageable pageable);

    Long countByStatus(String status);
}