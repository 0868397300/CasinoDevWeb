package sopvn.demo.game.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import sopvn.demo.game.entity.GameProviderEntity;
import sopvn.demo.game.entity.JackpotPoolEntity;

public interface GameProviderRepository extends JpaRepository<GameProviderEntity, Long> {
	// CHECK CODE IGNORE SPACE + IGNORE CURRENT ID
	@Query("""
			    SELECT COUNT(g) > 0
			    FROM GameProviderEntity g
			    WHERE LOWER(REPLACE(g.code,' ','')) = LOWER(REPLACE(:code,' ',''))
			    AND g.id <> :id
			""")
	boolean existsCodeIgnoreSpaceAndIdNot(@Param("code") String code, @Param("id") Long id);

	// CHECK NAME IGNORE SPACE + IGNORE CURRENT ID
	@Query("""
			    SELECT COUNT(g) > 0
			    FROM GameProviderEntity g
			    WHERE LOWER(REPLACE(g.name,' ','')) = LOWER(REPLACE(:name,' ',''))
			    AND g.id <> :id
			""")
	boolean existsNameIgnoreSpaceAndIdNot(@Param("name") String name, @Param("id") Long id);

	@Query("SELECT COUNT(g) > 0 FROM GameProviderEntity g WHERE LOWER(REPLACE(g.code,' ','')) = LOWER(REPLACE(:code,' ',''))")
	boolean existsCodeIgnoreSpace(@Param("code") String code);

	@Query("SELECT COUNT(g) > 0 FROM GameProviderEntity g WHERE LOWER(REPLACE(g.name,' ','')) = LOWER(REPLACE(:name,' ',''))")
	boolean existsNameIgnoreSpace(@Param("name") String name);

	@Query("SELECT g FROM GameProviderEntity g WHERE g.category.id = :cateId ORDER BY g.id DESC")
	Page<GameProviderEntity> findByCategoryIdPaging(@Param("cateId") Long cateId, Pageable pageable);
	List<GameProviderEntity> findByIsActive(Boolean isActive);
	@Query("SELECT g FROM GameProviderEntity g WHERE g.category.id = :cateId ORDER BY g.id DESC")
	List<GameProviderEntity> findAllByCateId(@Param("cateId") long cateId);
}
