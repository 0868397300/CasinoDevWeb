package sopvn.demo.admin.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import sopvn.demo.admin.entity.AuditLogEntity;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLogEntity, Long> {

    @Query("SELECT COUNT(a) FROM AuditLogEntity a WHERE a.createdAt BETWEEN :start AND :end")
    Long countByCreatedAtBetween(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT a FROM AuditLogEntity a JOIN FETCH a.actor u ORDER BY a.createdAt DESC")
    List<AuditLogEntity> findTop5AuditLogs(Pageable pageable);
}
