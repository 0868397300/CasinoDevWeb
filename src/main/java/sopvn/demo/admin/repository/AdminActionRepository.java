package sopvn.demo.admin.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import sopvn.demo.admin.entity.AdminActionEntity;

@Repository
public interface AdminActionRepository extends JpaRepository<AdminActionEntity, Long> {

	/**
	 * Tìm lý do admin gần thời điểm ledger được tạo. Dùng cho ADMIN_ADJUSTMENT và
	 * HOLD_RELEASE_MANUAL vì ledger cũ chỉ lưu adminId/holdId, không lưu actionId.
	 */
	@Query("SELECT a FROM AdminActionEntity a WHERE a.targetType = :targetType "
			+ "AND a.targetId = :targetId AND a.actionType = :actionType "
			+ "AND a.createdAt BETWEEN :fromTime AND :toTime ORDER BY a.createdAt DESC")
	java.util.List<AdminActionEntity> findMatchingActions(@Param("targetType") String targetType,
			@Param("targetId") Long targetId, @Param("actionType") String actionType,
			@Param("fromTime") LocalDateTime fromTime, @Param("toTime") LocalDateTime toTime);

	default Optional<AdminActionEntity> findClosestAction(String targetType, Long targetId, String actionType,
			LocalDateTime eventTime) {
		if (eventTime == null)
			return Optional.empty();
		return findMatchingActions(targetType, targetId, actionType, eventTime.minusSeconds(15),
				eventTime.plusSeconds(15)).stream().findFirst();
	}

	List<AdminActionEntity> findAllByOrderByCreatedAtDesc();

	@Query("""
			    SELECT a
			    FROM AdminActionEntity a
			    JOIN FETCH a.adminUser
			    ORDER BY a.createdAt DESC
			""")
	List<AdminActionEntity> findAllWithAdmin();

	@Query(value = """
			SELECT a
			FROM AdminActionEntity a
			JOIN FETCH a.adminUser
			""", countQuery = """
			SELECT COUNT(a)
			FROM AdminActionEntity a
			""")
	Page<AdminActionEntity> findAllWithAdmin(Pageable pageable);

	@Query("""
			select distinct a.actionType
			from AdminActionEntity a
			order by a.actionType
			""")
	List<String> findAllActionTypes();

	@Query("""
			select distinct a.targetType
			from AdminActionEntity a
			order by a.targetType
			""")
	List<String> findAllTargetTypes();
	@Query(value = """
		    SELECT a
		    FROM AdminActionEntity a
		    JOIN FETCH a.adminUser u
		    WHERE
		        (:action IS NULL OR :action = '' OR a.actionType = :action)
		    AND (:target IS NULL OR :target = '' OR a.targetType = :target)
		    AND (:admin IS NULL OR u.id = :admin)
		    AND (:from IS NULL OR a.createdAt >= :from)
		    AND (:to IS NULL OR a.createdAt <= :to)
		    """,
		    countQuery = """
		    SELECT COUNT(a)
		    FROM AdminActionEntity a
		    JOIN a.adminUser u
		    WHERE
		        (:action IS NULL OR :action = '' OR a.actionType = :action)
		    AND (:target IS NULL OR :target = '' OR a.targetType = :target)
		    AND (:admin IS NULL OR u.id = :admin)
		    AND (:from IS NULL OR a.createdAt >= :from)
		    AND (:to IS NULL OR a.createdAt <= :to)
		    """)
		Page<AdminActionEntity> search(
		        @Param("action") String action,
		        @Param("target") String target,
		        @Param("admin") Long admin,
		        @Param("from") LocalDateTime from,
		        @Param("to") LocalDateTime to,
		        Pageable pageable);

	Long countByCreatedAtBetween(LocalDateTime start, LocalDateTime end);
}

