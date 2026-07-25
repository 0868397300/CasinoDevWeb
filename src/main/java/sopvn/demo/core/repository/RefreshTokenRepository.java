package sopvn.demo.core.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import sopvn.demo.core.entity.RefreshTokenEntity;

public interface RefreshTokenRepository extends JpaRepository<RefreshTokenEntity, UUID> {

    @Modifying
    @Query("""
            update RefreshTokenEntity r
            set r.revokedAt = :now
            where r.user.id = :userId
              and r.revokedAt is null
            """)
    void revokeAll(Long userId, LocalDateTime now);
    
    
    
    
    @Query("""
            SELECT r
            FROM RefreshTokenEntity r
            LEFT JOIN FETCH r.user
            LEFT JOIN FETCH r.device
            ORDER BY r.createdAt DESC
        """)
        List<RefreshTokenEntity> findAllWithUserAndDevice();
    
    
    
    @Modifying
    @Query("""
    UPDATE RefreshTokenEntity r
    SET r.revokedAt = :now
    WHERE r.id = :id
    """)
    void revoke(UUID id, LocalDateTime now);
    
    @Query("""
    	    SELECT r
    	    FROM RefreshTokenEntity r
    	    LEFT JOIN FETCH r.user
    	    LEFT JOIN FETCH r.device
    	""")
    	Page<RefreshTokenEntity> findAllWithUserAndDevice(Pageable pageable);
    
    @Query("""
    		SELECT DISTINCT r.device.platform
    		FROM RefreshTokenEntity r
    		WHERE r.device.platform IS NOT NULL
    		ORDER BY r.device.platform
    		""")
    		List<String> findAllPlatforms();


    @Query("""
    		SELECT r
    		FROM RefreshTokenEntity r
    		JOIN FETCH r.user u
    		LEFT JOIN FETCH r.device d
    		WHERE
    		(:username = '' OR LOWER(u.username) LIKE LOWER(CONCAT('%', :username, '%')))

    		AND
    		(:platform = '' OR d.platform = :platform)

    		AND
    		(
    		    :status = ''

    		    OR

    		    (:status = 'ACTIVE'
    		        AND r.revokedAt IS NULL
    		        AND r.expiresAt > CURRENT_TIMESTAMP)

    		    OR

    		    (:status = 'EXPIRED'
    		        AND r.revokedAt IS NULL
    		        AND r.expiresAt <= CURRENT_TIMESTAMP)

    		    OR

    		    (:status = 'REVOKED'
    		        AND r.revokedAt IS NOT NULL)
    		)
    		ORDER BY r.createdAt DESC
    		""")
    		Page<RefreshTokenEntity> search(
    		        @Param("username") String username,
    		        @Param("platform") String platform,
    		        @Param("status") String status,
    		        Pageable pageable);
    
    
    
    
    
    
}