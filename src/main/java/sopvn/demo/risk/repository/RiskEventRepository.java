package sopvn.demo.risk.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import sopvn.demo.risk.entity.RiskEventEntity;

@Repository
	public interface RiskEventRepository extends JpaRepository<RiskEventEntity, Long> {

}
