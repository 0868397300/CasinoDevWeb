package sopvn.demo.core.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import sopvn.demo.core.entity.UserEntity;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserRepository extends JpaRepository<UserEntity, Long> {
    
    // Tìm user theo username (thường dùng cho login)
    Optional<UserEntity> findByUsername(String username);

    // Tìm user theo email
    Optional<UserEntity> findByEmail(String email);
    
    // Tìm user theo Public ID (UUID)
    Optional<UserEntity> findByPublicId(UUID publicId);
    
    
    
    
    
}