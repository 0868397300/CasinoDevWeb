package sopvn.demo.game.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import sopvn.demo.game.dto.GameActiveOptionDto;
import sopvn.demo.game.entity.GameEntity;
import sopvn.demo.game.entity.GameProviderEntity;

public interface GameAdminRepository extends JpaRepository<GameEntity, Long> {
	@Query("""
			    SELECT COUNT(g) > 0
			    FROM GameEntity g
			    WHERE LOWER(REPLACE(g.code,' ','')) = LOWER(REPLACE(:code,' ',''))
			    AND g.id <> :id
			""")
	boolean existsCodeIgnoreSpaceAndIdNot(@Param("code") String code, @Param("id") Long id);

	// CHECK NAME IGNORE SPACE + IGNORE CURRENT ID
	@Query("""
			    SELECT COUNT(g) > 0
			    FROM GameEntity g
			    WHERE LOWER(REPLACE(g.name,' ','')) = LOWER(REPLACE(:name,' ',''))
			    AND g.id <> :id
			""")
	boolean existsNameIgnoreSpaceAndIdNot(@Param("name") String name, @Param("id") Long id);

	// CHECK CODE IGNORE SPACE
	@Query("SELECT COUNT(g) > 0 FROM GameEntity g WHERE LOWER(REPLACE(g.code,' ','')) = LOWER(REPLACE(:code,' ',''))")
	boolean existsCodeIgnoreSpace(@Param("code") String code);

	@Query("SELECT COUNT(g) > 0 FROM GameEntity g WHERE LOWER(REPLACE(g.name,' ','')) = LOWER(REPLACE(:name,' ',''))")
	boolean existsNameIgnoreSpace(@Param("name") String name);

	@Query("""
			    SELECT g
			    FROM GameEntity g
			    LEFT JOIN FETCH g.category
			    LEFT JOIN FETCH g.provider
			    LEFT JOIN FETCH g.gameType
			    ORDER BY g.id DESC
			""")
	Page<GameEntity> findAllPaging(Pageable pageable);

	@Query(value = """
			SELECT DISTINCT g
			FROM GameEntity g
			LEFT JOIN FETCH g.category
			LEFT JOIN FETCH g.provider
			LEFT JOIN FETCH g.gameType
			JOIN g.tags t
			WHERE t.id = :tagId
			ORDER BY g.id DESC
			""", countQuery = """
			SELECT COUNT(DISTINCT g.id)
			FROM GameEntity g
			JOIN g.tags t
			WHERE t.id = :tagId
			""")
	Page<GameEntity> findAllPagingByTag(@Param("tagId") Long tagId, Pageable pageable);

	@Query("SELECT g FROM GameEntity g WHERE g.provider.id = :providerId")
	Page<GameEntity> findByProviderIdPaging(@Param("providerId") Long providerId, Pageable pageable);

	@Query("SELECT g FROM GameEntity g WHERE g.category.id = :cateId")
	// Check exist game in game rule
	Page<GameEntity> findByCategoryIdPaging(@Param("cateId") long cateId, Pageable pageable);

	@Query("""
			select count(gr) > 0
			from GameRuleSetEntity gr
			where gr.game.id = :gameId
			""")
	boolean existsRuleSetByGameId(@Param("gameId") Long gameId);
	@Query("""
		SELECT
        g.id AS id,
        g.code AS code,
        g.name AS name
		FROM GameEntity g
		WHERE g.status = 'ACTIVE' ORDER BY g.name ASC
			""")
	List<GameActiveOptionDto> findActiveGameOpstions();
}
