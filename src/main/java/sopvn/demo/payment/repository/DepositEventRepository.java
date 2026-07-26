package sopvn.demo.payment.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import sopvn.demo.payment.entity.DepositEventEntity;

@Repository
public interface DepositEventRepository extends JpaRepository<DepositEventEntity, Long> {

    boolean existsByDepositOrder_IdAndEventType(Long depositOrderId, String eventType);

    @Query(value = "SELECT e FROM DepositEventEntity e " +
           "LEFT JOIN FETCH e.depositOrder o " +
           "LEFT JOIN FETCH o.user u " +
           "WHERE (:keyword IS NULL OR :keyword = '' " +
           "   OR UPPER(o.orderCode) LIKE UPPER(CONCAT('%', :keyword, '%')) " +
           "   OR UPPER(u.username) LIKE UPPER(CONCAT('%', :keyword, '%')) " +
           "   OR UPPER(e.eventType) LIKE UPPER(CONCAT('%', :keyword, '%'))) " +
           "AND (:signatureOk IS NULL OR e.signatureOk = :signatureOk)",
           countQuery = "SELECT COUNT(e) FROM DepositEventEntity e LEFT JOIN e.depositOrder o LEFT JOIN o.user u " +
           "WHERE (:keyword IS NULL OR :keyword = '' " +
           "   OR UPPER(o.orderCode) LIKE UPPER(CONCAT('%', :keyword, '%')) " +
           "   OR UPPER(u.username) LIKE UPPER(CONCAT('%', :keyword, '%')) " +
           "   OR UPPER(e.eventType) LIKE UPPER(CONCAT('%', :keyword, '%'))) " +
           "AND (:signatureOk IS NULL OR e.signatureOk = :signatureOk)")
    Page<DepositEventEntity> searchEvents(@Param("keyword") String keyword,
                                          @Param("signatureOk") Boolean signatureOk,
                                          Pageable pageable);
}
