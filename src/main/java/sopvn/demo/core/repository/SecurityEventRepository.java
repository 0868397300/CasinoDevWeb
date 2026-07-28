package sopvn.demo.core.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sopvn.demo.core.entity.SecurityEventEntity;
import sopvn.demo.core.entity.UserEntity;
import java.time.LocalDateTime;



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
    	    where
    	        (:keyword is null or :keyword = ''
    	            or lower(e.user.username) like lower(concat('%', :keyword, '%'))
    	            or lower(coalesce(e.ip,'')) like lower(concat('%', :keyword, '%'))
    	            or lower(coalesce(e.userAgent,'')) like lower(concat('%', :keyword, '%')))
    	      and
    	        (:type is null or :type = '' or upper(e.type) = upper(:type))
    	    order by e.createdAt desc
    	""")
    	Page<SecurityEventEntity> searchEvents(
    	        @Param("keyword") String keyword,
    	        @Param("type") String type,
    	        Pageable pageable);
    
    
    
    
    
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
    	        Pageable pageable);
    
}





