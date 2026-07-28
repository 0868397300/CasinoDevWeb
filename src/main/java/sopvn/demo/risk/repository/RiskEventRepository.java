package sopvn.demo.risk.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import sopvn.demo.risk.entity.RiskEventEntity;

@Repository
	public interface RiskEventRepository extends JpaRepository<RiskEventEntity, Long> {
//	@Query("""
//			SELECT e
//			FROM RiskEventEntity e
//			JOIN FETCH e.user u
//			JOIN FETCH e.rule r
//			WHERE
//			(:username IS NULL OR :username='' OR LOWER(u.username) LIKE LOWER(CONCAT('%',:username,'%')))
//			AND
//			(:ruleId IS NULL OR r.id=:ruleId)
//			AND
//			(:severity IS NULL OR :severity='' OR e.severity=:severity)
//			AND
//			(:status IS NULL OR :status='' OR e.status=:status)
//			AND
//			(:from IS NULL OR e.createdAt>=:from)
//			AND
//			(:to IS NULL OR e.createdAt<=:to)
//			""")
//			Page<RiskEventEntity> search(
//			        String username,
//			        Long ruleId,
//			        String severity,
//			        String status,
//			        LocalDateTime from,
//			        LocalDateTime to,
//			        Pageable pageable);
	
	
	
	
	
	@Query("""
			SELECT e
			FROM RiskEventEntity e
			JOIN FETCH e.user
			JOIN FETCH e.rule
			WHERE
			(:username IS NULL OR :username = ''
			    OR LOWER(e.user.username) LIKE LOWER(CONCAT('%', :username, '%')))
			AND (:rule IS NULL OR e.rule.id = :rule)
			AND (:severity IS NULL OR :severity = '' OR e.severity = :severity)
			AND (:status IS NULL OR :status = '' OR e.status = :status)
			""")
			Page<RiskEventEntity> search(
					@Param("username") String username,
			        @Param("rule") Long rule,
			        @Param("severity") String severity,
			        @Param("status") String status,
			        Pageable pageable);
	@Query("select distinct severity from RiskEventEntity order by severity")
	List<String> findAllSeverity();

	@Query("select distinct status from RiskEventEntity order by status")
	List<String> findAllStatus();
	
	
	
	
	
	
	
}
