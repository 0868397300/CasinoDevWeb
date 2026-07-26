package sopvn.demo.risk.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import sopvn.demo.risk.entity.RiskRuleEntity;

@Repository
public interface RiskRuleRepository extends JpaRepository<RiskRuleEntity, Long> {

	
	@Query("""
		    SELECT r
		    FROM RiskRuleEntity r
		    WHERE (:code IS NULL OR :code = '' OR r.code LIKE %:code%)
		      AND (:name IS NULL OR :name = '' OR r.name LIKE %:name%)
		      AND (:active IS NULL OR r.isActive = :active)
		""")
		Page<RiskRuleEntity> search(
		        @Param("code") String code,
		        @Param("name") String name,
		        @Param("active") Boolean active,
		        Pageable pageable);
	
	
	
	
	
	
	
	
	
	
	
	
	
	
	
	
	
	
	
}
