package sopvn.demo.promo.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import sopvn.demo.promo.entity.MissionEntity;

@Repository
public interface MissionRepository extends JpaRepository<MissionEntity, Long> {

    /**
     * Admin search missions: filter keyword, period, isActive với pagination.
     * Không JOIN FETCH vì MissionEntity chỉ có scalar fields.
     */
    @Query(value = "SELECT m FROM MissionEntity m WHERE " +
                   "(:keyword IS NULL OR :keyword = '' OR " +
                   "LOWER(m.name) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
                   "LOWER(m.code) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
                   "AND (:period IS NULL OR :period = '' OR m.period = :period) " +
                   "AND (:isActive IS NULL OR m.isActive = :isActive)",
           countQuery = "SELECT COUNT(m) FROM MissionEntity m WHERE " +
                        "(:keyword IS NULL OR :keyword = '' OR " +
                        "LOWER(m.name) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
                        "LOWER(m.code) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
                        "AND (:period IS NULL OR :period = '' OR m.period = :period) " +
                        "AND (:isActive IS NULL OR m.isActive = :isActive)")
    Page<MissionEntity> searchMissions(@Param("keyword") String keyword,
                                       @Param("period") String period,
                                       @Param("isActive") Boolean isActive,
                                       Pageable pageable);

    boolean existsByCodeIgnoreCase(String code);

    Long countByIsActive(boolean isActive);

    // Đếm tổng completions của 1 mission — dùng để hiện thống kê
    @Query(value = "SELECT COUNT(1) FROM promo.mission_progress WHERE mission_id = ? AND status = N'COMPLETED'", nativeQuery = true)
    Long countCompletionsByMissionId(Long missionId);
}