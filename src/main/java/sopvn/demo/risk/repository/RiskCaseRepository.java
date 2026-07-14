package sopvn.demo.risk.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import sopvn.demo.risk.entity.RiskCaseEntity;

@Repository
public interface RiskCaseRepository extends JpaRepository<RiskCaseEntity, Long> {
    Long countByStatus(String status);
}
