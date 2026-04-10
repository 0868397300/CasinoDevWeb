package sopvn.demo.game.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import sopvn.demo.game.entity.GameCategoryEntity;

public interface GameCategoryRepository extends JpaRepository<GameCategoryEntity, Long> {
	// CHECK CODE IGNORE SPACE + IGNORE CURRENT ID
	@Query("""
			    SELECT COUNT(g) > 0
			    FROM GameCategoryEntity g
			    WHERE LOWER(REPLACE(g.code,' ','')) = LOWER(REPLACE(:code,' ',''))
			    AND g.id <> :id
			""")
	boolean existsCodeIgnoreSpaceAndIdNot(@Param("code") String code, @Param("id") Long id);

	// CHECK NAME IGNORE SPACE + IGNORE CURRENT ID
	@Query("""
			    SELECT COUNT(g) > 0
			    FROM GameCategoryEntity g
			    WHERE LOWER(REPLACE(g.name,' ','')) = LOWER(REPLACE(:name,' ',''))
			    AND g.id <> :id
			""")
	boolean existsNameIgnoreSpaceAndIdNot(@Param("name") String name, @Param("id") Long id);

	@Query("SELECT COUNT(g) > 0 FROM GameCategoryEntity g WHERE LOWER(REPLACE(g.code,' ','')) = LOWER(REPLACE(:code,' ',''))")
	boolean existsCodeIgnoreSpace(@Param("code") String code);

	@Query("SELECT COUNT(g) > 0 FROM GameCategoryEntity g WHERE LOWER(REPLACE(g.name,' ','')) = LOWER(REPLACE(:name,' ',''))")
	boolean existsNameIgnoreSpace(@Param("name") String name);

	@Query("SELECT g FROM GameCategoryEntity g ORDER BY g.id DESC")
	Page<GameCategoryEntity> findAllPaging(Pageable pageable);

	// Check trung displayorder
	@Query("""
			SELECT COUNT(g) > 0 FROM GameCategoryEntity g WHERE g.displayOrder = :displayOrder
			""")
	boolean existsDisplayOrder(@Param("displayOrder") Integer displayOrder);

	@Query("""
			SELECT COUNT(g) > 0 FROM  GameCategoryEntity g WHERE g.displayOrder = :displayOrder and g.id <>:id
			""")
	boolean existsDisplayOrderAndIdNot(@Param("displayOrder") Integer displayOrder, @Param("id") Long id);
	//Get active Cate
	List<GameCategoryEntity> findByIsActive(Boolean isActive);
}
