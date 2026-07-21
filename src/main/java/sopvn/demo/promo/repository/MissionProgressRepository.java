package sopvn.demo.promo.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import sopvn.demo.promo.entity.MissionProgressEntity;

import java.util.List;
import java.util.Optional;

@Repository
public interface MissionProgressRepository extends JpaRepository<MissionProgressEntity, Long> {

    List<MissionProgressEntity> findByUser_IdOrderByUpdatedAtDesc(Long userId);

    Optional<MissionProgressEntity> findFirstByMission_IdAndUser_IdOrderByUpdatedAtDesc(Long missionId, Long userId);
}