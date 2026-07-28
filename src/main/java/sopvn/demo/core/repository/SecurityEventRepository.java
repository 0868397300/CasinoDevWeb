package sopvn.demo.core.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sopvn.demo.core.entity.SecurityEventEntity;
import sopvn.demo.core.entity.UserEntity;

public interface SecurityEventRepository extends JpaRepository<SecurityEventEntity, Long> {

    @Query("""
            select e
            from SecurityEventEntity e
            where e.user.id = :userId
              and (
                    :type = 'ALL'
                    or (:type = 'PASSWORD' and upper(e.type) like '%PASSWORD%')
                    or (:type = 'OTHER' and upper(e.type) not in ('LOGIN', 'REGISTER') and upper(e.type) not like '%PASSWORD%')
                    or upper(e.type) = :type
                  )
              and (
                    :q is null or :q = ''
                    or lower(coalesce(e.ip, '')) like lower(concat('%', :q, '%'))
                    or lower(coalesce(e.userAgent, '')) like lower(concat('%', :q, '%'))
                    or lower(coalesce(e.type, '')) like lower(concat('%', :q, '%'))
                  )
            """)
    Page<SecurityEventEntity> searchByUser(@Param("userId") Long userId,
                                           @Param("type") String type,
                                           @Param("q") String q,
                                           Pageable pageable);

    @Query("""
            select count(e)
            from SecurityEventEntity e
            where e.user.id = :userId and upper(e.type) = :type
            """)
    long countByUserAndType(@Param("userId") Long userId, @Param("type") String type);

    @Query("""
            select count(e)
            from SecurityEventEntity e
            where e.user.id = :userId and upper(e.type) like '%PASSWORD%'
            """)
    long countPasswordEvents(@Param("userId") Long userId);

    @Query("""
            select count(e)
            from SecurityEventEntity e
            where e.user.id = :userId
              and upper(e.type) not in ('LOGIN', 'REGISTER')
              and upper(e.type) not like '%PASSWORD%'
            """)
    long countOtherEvents(@Param("userId") Long userId);
    
    
    
    List<SecurityEventEntity> findByUserId(Long userId)  ;
    
    List<SecurityEventEntity> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<SecurityEventEntity> findByUserIdOrderByCreatedAtAsc(Long userId);
    
    
    
    
    
    
    
    @Query("""
            select e
            from SecurityEventEntity e
            join fetch e.user
            order by e.createdAt desc
            """)
    Page<SecurityEventEntity> findAllWithUser(Pageable pageable);    
    
    
    
    
    SecurityEventEntity findTopByUserIdAndTypeOrderByCreatedAtDesc(
            Long userId,
            String type
    );
    @Query("""
    	    select e
    	    from SecurityEventEntity e
    	    where e.user.id = :userId
    	      and e.type = 'LOGIN_SUCCESS'
    	      and e.createdAt < :createdAt
    	    order by e.createdAt desc
    	""")
    	List<SecurityEventEntity> findPreviousLogin(
    	        @Param("userId") Long userId,
    	        @Param("createdAt") LocalDateTime createdAt,
    	        Pageable pageable
    	);
    
    
    
    @Query("""
    	    select count(e)
    	    from SecurityEventEntity e
    	    where e.user.id = :userId
    	      and upper(e.type) = 'LOGIN_FAILED'
    	      and e.createdAt >= :time
    	""")
    	long countFailedLoginByUser(
    	        @Param("userId") Long userId,
    	        @Param("time") LocalDateTime time
    	);
    
    
    @Query("""
    		SELECT e
    		FROM SecurityEventEntity e
    		LEFT JOIN FETCH e.user u
    		WHERE
    		(
    		    :keyword IS NULL OR :keyword = ''
    		    OR LOWER(u.username) LIKE LOWER(CONCAT('%', :keyword, '%'))
    		    OR LOWER(e.ip) LIKE LOWER(CONCAT('%', :keyword, '%'))
    		)
    		AND
    		(
    		    :type IS NULL OR :type = ''
    		    OR e.type = :type
    		)
    		ORDER BY e.createdAt DESC
    		""")
    		Page<SecurityEventEntity> searchEvents(
    		        @Param("keyword") String keyword,
    		        @Param("type") String type,
    		        Pageable pageable);

    
    
    
    
}