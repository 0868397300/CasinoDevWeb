package sopvn.demo.admin.repository;

import java.time.LocalDateTime;
import java.util.Optional;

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
    @Query("SELECT a FROM AdminActionEntity a WHERE a.targetType = :targetType " +
           "AND a.targetId = :targetId AND a.actionType = :actionType " +
           "AND a.createdAt BETWEEN :fromTime AND :toTime ORDER BY a.createdAt DESC")
    java.util.List<AdminActionEntity> findMatchingActions(
            @Param("targetType") String targetType,
            @Param("targetId") Long targetId,
            @Param("actionType") String actionType,
            @Param("fromTime") LocalDateTime fromTime,
            @Param("toTime") LocalDateTime toTime);

    default Optional<AdminActionEntity> findClosestAction(String targetType, Long targetId,
                                                           String actionType, LocalDateTime eventTime) {
        if (eventTime == null) return Optional.empty();
        return findMatchingActions(targetType, targetId, actionType,
                eventTime.minusSeconds(15), eventTime.plusSeconds(15)).stream().findFirst();
    }
}
