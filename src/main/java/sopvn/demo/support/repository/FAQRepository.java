package sopvn.demo.support.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import sopvn.demo.support.entity.FaqEntity;
import sopvn.demo.support.entity.NotificationEntity;


public interface FAQRepository extends JpaRepository<FaqEntity, Long>{
	  @Query("""
		        SELECT f
		        FROM FaqEntity f
		        WHERE
		            (:category IS NULL OR :category = '' OR f.category = :category)
		        AND
		            (:keyword IS NULL OR :keyword = ''
		             OR LOWER(f.question) LIKE LOWER(CONCAT('%',:keyword,'%'))
		             OR LOWER(f.answer) LIKE LOWER(CONCAT('%',:keyword,'%')))
		        AND
		            (:active IS NULL OR f.isActive = :active)
		        ORDER BY f.displayOrder ASC,f.id DESC
		        """)
		    Page<FaqEntity> search(
		            @Param("category") String category,
		            @Param("keyword") String keyword,
		            @Param("active") Boolean active,
		            Pageable pageable);

	
	
	
	
	
	
	
	
	
}
