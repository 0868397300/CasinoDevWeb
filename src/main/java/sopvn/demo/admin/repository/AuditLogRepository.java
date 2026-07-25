package sopvn.demo.admin.repository;

import org.springframework.data.domain.Page;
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
    
//
//    @Query("""
//        SELECT a
//        FROM AuditLogEntity a
//        JOIN FETCH a.actor u
//        WHERE
//        (:actor IS NULL OR u.id = :actor)
//        AND (:role IS NULL OR a.actorRole = :role)
//        AND (:action IS NULL OR a.action = :action)
//        AND (:targetType IS NULL OR a.targetType = :targetType)
//        AND (:targetId IS NULL OR a.targetId = :targetId)
//        AND (:from IS NULL OR a.createdAt >= :from)
//        AND (:to IS NULL OR a.createdAt <= :to)
//        ORDER BY a.createdAt DESC
//    """)
//    List<AuditLogEntity> search(
//            @Param("actor") Long actor,
//            @Param("role") String role,
//            @Param("action") String action,
//            @Param("targetType") String targetType,
//            @Param("targetId") Long targetId,
//            @Param("from") LocalDateTime from,
//            @Param("to") LocalDateTime to
//    );

    @Query("""
        SELECT a
        FROM AuditLogEntity a
        JOIN FETCH a.actor
        ORDER BY a.createdAt DESC
    """)
    List<AuditLogEntity> findAllWithActor();



    @Query("select distinct a.actorRole from AuditLogEntity a order by a.actorRole")
    List<String> findAllRoles();



    @Query("select distinct a.action from AuditLogEntity a order by a.action")
    List<String> findAllActions();



    @Query("select distinct a.targetType from AuditLogEntity a order by a.targetType")
    List<String> findAllTargetTypes();
    
    
    
    
    
    
    
    
    
    
    
    
    @Query("""
    	    SELECT a
    	    FROM AuditLogEntity a
    	    JOIN FETCH a.actor u
    	    WHERE
    	    (:actor IS NULL OR u.id = :actor)
    	    AND (:role IS NULL OR a.actorRole = :role)
    	    AND (:action IS NULL OR a.action = :action)
    	    AND (:targetType IS NULL OR a.targetType = :targetType)
    	    AND (:targetId IS NULL OR a.targetId = :targetId)
    	    AND (:from IS NULL OR a.createdAt >= :from)
    	    AND (:to IS NULL OR a.createdAt <= :to)
    	""")
    	Page<AuditLogEntity> search(
    	        @Param("actor") Long actor,
    	        @Param("role") String role,
    	        @Param("action") String action,
    	        @Param("targetType") String targetType,
    	        @Param("targetId") Long targetId,
    	        @Param("from") LocalDateTime from,
    	        @Param("to") LocalDateTime to,
    	        Pageable pageable
    	);
    
    
    
    
    
    
    
    
    
    
    
    
    
    
    
    
    

}