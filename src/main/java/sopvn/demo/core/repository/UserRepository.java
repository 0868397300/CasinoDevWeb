package sopvn.demo.core.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import sopvn.demo.core.entity.UserEntity;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserRepository extends JpaRepository<UserEntity, Long>  {
    
    // Tìm user theo username (thường dùng cho login)
    Optional<UserEntity> findByUsername(String username);

    // Tìm user theo email
    Optional<UserEntity> findByEmail(String email);
    
    // Tìm user theo Public ID (UUID)
    Optional<UserEntity> findByPublicId(UUID publicId);
    
    @Query("""
    		SELECT DISTINCT u
    		FROM UserEntity u
    		LEFT JOIN u.roles r
    		WHERE
    		(:username IS NULL OR :username = '' OR LOWER(u.username) LIKE LOWER(CONCAT('%', :username, '%')))
    		AND (:email IS NULL OR :email = '' OR LOWER(u.email) LIKE LOWER(CONCAT('%', :email, '%')))
    		AND (:phone IS NULL OR :phone = '' OR u.phone LIKE CONCAT('%', :phone, '%'))
    		AND (:status IS NULL OR :status = '' OR u.status = :status)
    		AND (:role IS NULL OR :role = '' OR r.name = :role)
    		""")
    		Page<UserEntity> searchUsers(
    		        @Param("username") String username,
    		        @Param("email") String email,
    		        @Param("phone") String phone,
    		        @Param("status") String status,
    		        @Param("role") String role,
    		        Pageable pageable
    		);
    
    
    
}