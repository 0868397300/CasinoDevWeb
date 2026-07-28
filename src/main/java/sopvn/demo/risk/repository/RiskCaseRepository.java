package sopvn.demo.risk.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import sopvn.demo.risk.entity.RiskCaseEntity;

@Repository
public interface RiskCaseRepository extends JpaRepository<RiskCaseEntity, Long> {
    Long countByStatus(String status);
    
//    @Query("""
//            SELECT r
//            FROM RiskCaseEntity r
//            LEFT JOIN FETCH r.riskEvent e
//            LEFT JOIN FETCH r.assignedAdmin a
//            WHERE 
//            (:status IS NULL OR r.status = :status)
//            ORDER BY r.id DESC
//        """)
//        Page<RiskCaseEntity> search(
//                @Param("status") String status,
//                Pageable pageable
//        );
    @EntityGraph(attributePaths = {"riskEvent", "assignedAdmin"})
    @Query("""
    SELECT r
    FROM RiskCaseEntity r
    WHERE (:status IS NULL OR :status='' OR r.status=:status)
    ORDER BY r.id DESC
    """)
    Page<RiskCaseEntity> search(
            @Param("status") String status,
            Pageable pageable
    );
    
    
    
    
    
    
    
    
    
    
    
}
